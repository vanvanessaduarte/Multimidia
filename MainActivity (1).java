package br.central;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.service.notification.NotificationListenerService;
import android.location.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity implements LocationListener {
    private float s = 1;
    private SharedPreferences prefs;
    private TextView radioApp, musica, artista;
    private MapaView mapa;
    private LinearLayout tela, cartaoRadio, cartaoSpotify;
    private TextView botaoMapa;
    private String fonte = "";
    private boolean receptorAtivo;
    private final Handler relogioTroca = new Handler(Looper.getMainLooper());
    private final AudioManager.OnAudioFocusChangeListener foco = f -> { };
    private static final String SPOTIFY = "com.spotify.music";
    private final ArrayDeque<ApplicationInfo> fila = new ArrayDeque<>();
    private static final int REQ_EXCLUIR = 10;

    private final BroadcastReceiver spotify = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String faixa = i.getStringExtra("track");
            if (faixa != null) {
                musica.setText(faixa);
                artista.setText(i.getStringExtra("artist"));
            }
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("central", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        s = Math.min(m.widthPixels / 1024f, m.heightPixels / 600f);
        montarTela();

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 1);
        }
        if (!prefs.getBoolean("limpezaVista", false)) {
            prefs.edit().putBoolean("limpezaVista", true).apply();
            escolherApps();
        }
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter("com.spotify.music.metadatachanged");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(spotify, f, Context.RECEIVER_EXPORTED);
        else registerReceiver(spotify, f);
        receptorAtivo = true;
    }

    // Fora da tela, o app não consome nada: sem receptor, GPS, rede ou imagens.
    @Override protected void onStop() {
        if (receptorAtivo) unregisterReceiver(spotify);
        receptorAtivo = false;
        mapa.soltar();
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        iniciarGps();
    }

    @Override protected void onPause() {
        super.onPause();
        ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(this);
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        iniciarGps();
    }

    @Override public void onBackPressed() { /* tela inicial: não sai */ }

    // ---------- Tela ----------

    private int px(float v) { return Math.round(v * s); }

    private GradientDrawable fundo(int cor, float raio) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(cor);
        d.setCornerRadius(px(raio));
        return d;
    }

    private TextView texto(String t, float tam, int cor, boolean negrito) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(0, px(tam));
        v.setTextColor(cor);
        v.setSingleLine(true);
        if (negrito) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private TextView botao(String t, float tam, int cor, int corTexto, View.OnClickListener acao) {
        TextView v = texto(t, tam, corTexto, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(fundo(cor, 16));
        v.setOnClickListener(acao);
        return v;
    }

    private LinearLayout coluna() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout linha() {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams peso(float largura, float altura, float p, float margemEsq) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                largura < 0 ? -1 : px(largura), altura < 0 ? -1 : px(altura), p);
        lp.leftMargin = px(margemEsq);
        return lp;
    }

    private void montarTela() {
        tela = coluna();
        tela.setBackgroundColor(0xFF05090C);
        tela.setPadding(px(12), px(12), px(12), px(12));

        LinearLayout topo = linha();
        TextClock relogio = new TextClock(this);
        relogio.setFormat24Hour("HH:mm '| Valnei Inácio'");
        relogio.setFormat12Hour("HH:mm '| Valnei Inácio'");
        relogio.setTextSize(0, px(22));
        relogio.setTextColor(Color.WHITE);
        topo.addView(relogio, new LinearLayout.LayoutParams(0, -2, 1));
        topo.addView(botao("Limpar apps", 17, 0xFF17222A, Color.WHITE, v -> escolherApps()), peso(150, 36, 0, 0));
        topo.addView(botao("Otimizar", 17, 0xFF17222A, Color.WHITE, v -> otimizar()), peso(130, 36, 0, 10));
        topo.addView(botao("Todos os apps", 17, 0xFF17222A, Color.WHITE, v -> abrirTodos()), peso(160, 36, 0, 10));
        tela.addView(topo, new LinearLayout.LayoutParams(-1, px(40)));

        LinearLayout corpo = new LinearLayout(this);
        LinearLayout.LayoutParams lpCorpo = new LinearLayout.LayoutParams(-1, 0, 1);
        lpCorpo.topMargin = px(10);
        tela.addView(corpo, lpCorpo);

        LinearLayout esquerda = coluna();
        corpo.addView(esquerda, new LinearLayout.LayoutParams(px(420), -1));

        // Rádio
        LinearLayout radio = cartaoRadio = cartao(0xFF12262C);
        radio.addView(texto("RÁDIO", 24, 0xFF3DDBD0, true));
        radioApp = texto(nomeDoApp("radio", "Toque para escolher o app"), 30, Color.WHITE, true);
        radioApp.setGravity(Gravity.CENTER_VERTICAL);
        radio.addView(radioApp, new LinearLayout.LayoutParams(-1, 0, 1));
        radio.setOnClickListener(v -> abrirAtalho("radio"));
        radio.setOnLongClickListener(v -> { escolherAtalho("radio"); return true; });
        LinearLayout br = linha();
        br.addView(botao("⏮", 30, 0xFF21414A, Color.WHITE, v -> comandoRadio(KeyEvent.KEYCODE_MEDIA_PREVIOUS)), peso(0, 60, 1, 0));
        br.addView(botao("⏭", 30, 0xFF21414A, Color.WHITE, v -> comandoRadio(KeyEvent.KEYCODE_MEDIA_NEXT)), peso(0, 60, 1, 12));
        radio.addView(br);
        esquerda.addView(radio, new LinearLayout.LayoutParams(-1, 0, 200));

        // Spotify
        LinearLayout sp = cartaoSpotify = cartao(0xFF10301F);
        LinearLayout cabecalho = linha();
        cabecalho.addView(texto("SPOTIFY", 24, 0xFF3EE07A, true), new LinearLayout.LayoutParams(0, -2, 1));
        cabecalho.addView(botao("≡ Próximas", 18, 0xFF1D4A33, Color.WHITE, v -> proximas()), peso(140, 40, 0, 0));
        sp.addView(cabecalho);
        LinearLayout info = coluna();
        info.setGravity(Gravity.CENTER_VERTICAL);
        musica = texto("Spotify", 26, Color.WHITE, true);
        artista = texto("Toque aqui para abrir", 18, 0xFFB9D3C4, false);
        info.addView(musica);
        info.addView(artista);
        sp.addView(info, new LinearLayout.LayoutParams(-1, 0, 1));
        sp.setOnClickListener(v -> ativar(SPOTIFY, () -> abrirPacote(SPOTIFY)));
        LinearLayout bs = linha();
        bs.addView(botao("⏮", 30, 0xFF1D4A33, Color.WHITE, v -> comandoSpotify(KeyEvent.KEYCODE_MEDIA_PREVIOUS)), peso(0, 60, 1, 0));
        bs.addView(botao("⏯", 32, 0xFF3EE07A, 0xFF06140C, v -> comandoSpotify(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)), peso(0, 60, 1.4f, 12));
        bs.addView(botao("⏭", 30, 0xFF1D4A33, Color.WHITE, v -> comandoSpotify(KeyEvent.KEYCODE_MEDIA_NEXT)), peso(0, 60, 1, 12));
        sp.addView(bs);
        LinearLayout.LayoutParams lpSp = new LinearLayout.LayoutParams(-1, 0, 200);
        lpSp.topMargin = px(10);
        esquerda.addView(sp, lpSp);

        // Atalhos (segure para trocar o app)
        LinearLayout atalhos = linha();
        String[][] itens = {{"musica", "♫\nMúsica"}, {"video", "▣\nVídeo"}, {"youtube", "▶\nYouTube"}};
        int[] cores = {0xFF3DDBD0, 0xFF7CC4FF, 0xFFFF6A5E};
        for (int i = 0; i < itens.length; i++) {
            final String chave = itens[i][0];
            TextView t = botao(itens[i][1], 22, 0xFF17222A, cores[i], v -> abrirAtalho(chave));
            t.setSingleLine(false);
            t.setOnLongClickListener(v -> { escolherAtalho(chave); return true; });
            atalhos.addView(t, peso(0, -1, 1, i == 0 ? 0 : 10));
        }
        LinearLayout.LayoutParams lpAt = new LinearLayout.LayoutParams(-1, 0, 106);
        lpAt.topMargin = px(10);
        esquerda.addView(atalhos, lpAt);

        mapa = new MapaView(this);
        mapa.setOnClickListener(v -> abrirNavegacao());
        LinearLayout.LayoutParams lpMapa = new LinearLayout.LayoutParams(0, -1, 1);
        lpMapa.leftMargin = px(12);
        FrameLayout areaMapa = new FrameLayout(this);
        areaMapa.addView(mapa, new FrameLayout.LayoutParams(-1, -1));
        botaoMapa = botao("", 18, 0xFF05090C, Color.WHITE, v -> pausarMapa(!mapa.pausado));
        FrameLayout.LayoutParams lpPausa = new FrameLayout.LayoutParams(px(190), px(56), Gravity.TOP | Gravity.END);
        lpPausa.setMargins(0, px(48), px(14), 0);
        areaMapa.addView(botaoMapa, lpPausa);
        corpo.addView(areaMapa, lpMapa);
        pausarMapa(prefs.getBoolean("mapaPausado", false));
        fonte = prefs.getString("fonte", "");
        marcarFonte();
        setContentView(tela);
    }

    private LinearLayout cartao(int cor) {
        LinearLayout c = coluna();
        c.setBackground(fundo(cor, 22));
        c.setPadding(px(22), px(12), px(22), px(14));
        return c;
    }

    // ---------- Apps e atalhos ----------

    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private void tecla(int codigo) {
        AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE);
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, codigo));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, codigo));
    }

    private void abrir(Intent i) {
        try { startActivity(i); }
        catch (Exception e) { aviso("Esta central não permite abrir essa função."); }
    }

    private boolean abrirPacote(String pacote) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pacote);
        if (i == null) { aviso("App não instalado."); return false; }
        abrir(i);
        return true;
    }

    private String nomeDoApp(String chave, String padrao) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(prefs.getString(chave, ""), 0)).toString();
        } catch (Exception e) { return padrao; }
    }

    private void abrirAtalho(String chave) {
        String pacote = prefs.getString(chave, chave.equals("youtube") ? "com.google.android.youtube" : null);
        if (pacote == null || getPackageManager().getLaunchIntentForPackage(pacote) == null) escolherAtalho(chave);
        else ativar(pacote, () -> abrirPacote(pacote));
    }

    // ---------- Uma fonte por vez ----------

    /** Para o que estiver tocando antes de ligar a nova fonte. */
    private void ativar(String pacote, Runnable depois) {
        relogioTroca.removeCallbacksAndMessages(null);
        if (pacote.equals(fonte)) { depois.run(); return; }
        AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (a.isMusicActive()) tecla(KeyEvent.KEYCODE_MEDIA_PAUSE);
        a.requestAudioFocus(foco, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        fonte = pacote;
        prefs.edit().putString("fonte", pacote).apply();
        marcarFonte();
        relogioTroca.postDelayed(() -> {
            a.abandonAudioFocus(foco);
            depois.run();
        }, 500);
    }

    private void marcarFonte() {
        boolean radio = !fonte.isEmpty() && fonte.equals(prefs.getString("radio", ""));
        cartaoRadio.setAlpha(fonte.isEmpty() || radio ? 1f : 0.45f);
        cartaoSpotify.setAlpha(fonte.isEmpty() || fonte.equals(SPOTIFY) ? 1f : 0.45f);
    }

    private void comandoRadio(int codigo) {
        if (!fonte.isEmpty() && fonte.equals(prefs.getString("radio", ""))) tecla(codigo);
        else abrirAtalho("radio");
    }

    private void comandoSpotify(int codigo) {
        boolean trocando = !fonte.equals(SPOTIFY);
        ativar(SPOTIFY, () -> {
            MediaController c = controleSpotify();
            if (c != null) {
                MediaController.TransportControls tc = c.getTransportControls();
                PlaybackState e = c.getPlaybackState();
                boolean tocando = e != null && e.getState() == PlaybackState.STATE_PLAYING;
                if (trocando) tc.play();
                else if (codigo == KeyEvent.KEYCODE_MEDIA_NEXT) tc.skipToNext();
                else if (codigo == KeyEvent.KEYCODE_MEDIA_PREVIOUS) tc.skipToPrevious();
                else if (tocando) tc.pause();
                else tc.play();
                return;
            }
            int tecla = trocando ? KeyEvent.KEYCODE_MEDIA_PLAY : codigo;
            for (int acao : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) {
                sendBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(SPOTIFY)
                        .putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(acao, tecla)));
            }
            if (trocando) relogioTroca.postDelayed(() -> {
                if (!((AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive()) abrirPacote(SPOTIFY);
            }, 1500);
        });
    }

    // ---------- Próximas músicas do Spotify ----------

    private boolean temAcesso() {
        String ativos = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return ativos != null && ativos.contains(getPackageName() + "/");
    }

    private MediaController controleSpotify() {
        if (!temAcesso()) return null;
        try {
            MediaSessionManager m = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            for (MediaController c : m.getActiveSessions(new ComponentName(this, Escuta.class)))
                if (SPOTIFY.equals(c.getPackageName())) return c;
        } catch (SecurityException e) { /* acesso ainda não liberado */ }
        return null;
    }

    private void proximas() {
        if (!temAcesso()) {
            new AlertDialog.Builder(this).setTitle("Liberar uma vez")
                    .setMessage("Para ler a fila do Spotify, ative o Central Carro em Acesso a notificações.")
                    .setPositiveButton("Abrir", (d, w) -> abrir(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")))
                    .setNegativeButton("Agora não", null).show();
            return;
        }
        MediaController c = controleSpotify();
        if (c == null) { aviso("Toque em ⏯ para iniciar o Spotify."); return; }
        List<MediaSession.QueueItem> fila = c.getQueue();
        List<MediaSession.QueueItem> seguintes = new ArrayList<>();
        if (fila != null) {
            long atual = c.getPlaybackState() == null ? -1 : c.getPlaybackState().getActiveQueueItemId();
            int inicio = 0;
            for (int i = 0; i < fila.size(); i++) if (fila.get(i).getQueueId() == atual) inicio = i + 1;
            for (int i = inicio; i < fila.size() && seguintes.size() < 10; i++) seguintes.add(fila.get(i));
        }
        if (seguintes.isEmpty()) { aviso("O Spotify não informou a fila. Abrindo o app."); abrirPacote(SPOTIFY); return; }
        String[] titulos = new String[seguintes.size()];
        for (int i = 0; i < titulos.length; i++) {
            CharSequence nome = seguintes.get(i).getDescription().getTitle();
            CharSequence quem = seguintes.get(i).getDescription().getSubtitle();
            titulos[i] = (nome == null ? "Sem título" : nome) + (quem == null ? "" : " · " + quem);
        }
        new AlertDialog.Builder(this).setTitle("Próximas músicas")
                .setItems(titulos, (d, i) -> c.getTransportControls().skipToQueueItem(seguintes.get(i).getQueueId()))
                .setNegativeButton("Fechar", null).show();
    }

    /** Vazio de propósito: só existe para o Android liberar a leitura da fila. */
    public static class Escuta extends NotificationListenerService { }

    private void pausarMapa(boolean pausar) {
        mapa.pausado = pausar;
        prefs.edit().putBoolean("mapaPausado", pausar).apply();
        botaoMapa.setText(pausar ? "▶ Ligar mapa" : "⏸ Pausar mapa");
        if (pausar) {
            ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(this);
            mapa.soltar();
        } else iniciarGps();
        mapa.invalidate();
    }

    private List<ApplicationInfo> appsComIcone() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> lista = new ArrayList<>();
        for (ApplicationInfo a : pm.getInstalledApplications(0)) {
            if (a.enabled && !a.packageName.equals(getPackageName())
                    && pm.getLaunchIntentForPackage(a.packageName) != null) lista.add(a);
        }
        Collections.sort(lista, new ApplicationInfo.DisplayNameComparator(pm));
        return lista;
    }

    private String[] nomes(List<ApplicationInfo> lista) {
        String[] n = new String[lista.size()];
        for (int i = 0; i < n.length; i++) n[i] = getPackageManager().getApplicationLabel(lista.get(i)).toString();
        return n;
    }

    private void escolherAtalho(String chave) {
        List<ApplicationInfo> lista = appsComIcone();
        new AlertDialog.Builder(this).setTitle("Qual app abrir?")
                .setItems(nomes(lista), (d, i) -> {
                    prefs.edit().putString(chave, lista.get(i).packageName).apply();
                    if (chave.equals("radio")) radioApp.setText(nomeDoApp("radio", ""));
                }).show();
    }

    private void abrirTodos() {
        List<ApplicationInfo> lista = appsComIcone();
        new AlertDialog.Builder(this).setTitle("Todos os apps")
                .setItems(nomes(lista), (d, i) -> abrirPacote(lista.get(i).packageName)).show();
    }

    // ---------- Limpeza ----------

    private boolean protegido(String p) {
        String[] essenciais = {"com.android.settings", "com.android.systemui", "com.google.android.gms",
                "com.android.vending", "com.android.packageinstaller", "com.google.android.packageinstaller",
                "com.android.bluetooth", "com.android.phone", "com.android.documentsui"};
        for (String e : essenciais) if (p.equals(e)) return true;
        String n = p.toLowerCase(Locale.ROOT);
        // apps do fabricante que costumam controlar o hardware do carro
        for (String t : new String[]{"radio", "canbus", "carsetting", "mcu", "bluetooth", "launcher", "camera", "avin"})
            if (n.contains(t)) return true;
        return false;
    }

    private void escolherApps() {
        List<ApplicationInfo> lista = new ArrayList<>();
        for (ApplicationInfo a : appsComIcone()) if (!protegido(a.packageName)) lista.add(a);
        String[] n = nomes(lista);
        for (int i = 0; i < n.length; i++)
            if ((lista.get(i).flags & ApplicationInfo.FLAG_SYSTEM) != 0) n[i] += "  (sistema: só desativar)";
        boolean[] marcados = new boolean[n.length];
        new AlertDialog.Builder(this).setTitle("Marque os apps que quer excluir")
                .setMultiChoiceItems(n, marcados, (d, i, v) -> marcados[i] = v)
                .setNegativeButton("Agora não", null)
                .setPositiveButton("Continuar", (d, w) -> confirmar(lista, marcados)).show();
    }

    private void confirmar(List<ApplicationInfo> lista, boolean[] marcados) {
        List<ApplicationInfo> escolhidos = new ArrayList<>();
        for (int i = 0; i < marcados.length; i++) if (marcados[i]) escolhidos.add(lista.get(i));
        if (escolhidos.isEmpty()) return;
        StringBuilder t = new StringBuilder();
        for (String nome : nomes(escolhidos)) t.append("• ").append(nome).append('\n');
        t.append("\nO Android vai pedir confirmação para cada um. Nos apps de sistema, toque em Desativar e depois em Voltar.");
        new AlertDialog.Builder(this).setTitle("Excluir " + escolhidos.size() + " app(s)?")
                .setMessage(t.toString())
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", (d, w) -> {
                    fila.clear();
                    fila.addAll(escolhidos);
                    proximo();
                }).show();
    }

    private void proximo() {
        ApplicationInfo a = fila.poll();
        if (a == null) return;
        boolean sistema = (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
        Intent i = new Intent(sistema ? Settings.ACTION_APPLICATION_DETAILS_SETTINGS : Intent.ACTION_DELETE,
                Uri.parse("package:" + a.packageName));
        try { startActivityForResult(i, REQ_EXCLUIR); }
        catch (Exception e) { aviso("Não foi possível abrir: " + a.packageName); proximo(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent d) {
        if (req == REQ_EXCLUIR) proximo();
    }

    // ---------- Otimização ----------

    private void otimizar() {
        String[] op = {
                "1. Definir como tela inicial",
                "2. Sobre o dispositivo (toque 7x em Número da versão)",
                "3. Opções do desenvolvedor (animações e processos)",
                "4. Gerenciar todos os aplicativos"};
        String[] acoes = {Settings.ACTION_HOME_SETTINGS, Settings.ACTION_DEVICE_INFO_SETTINGS,
                Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS};
        new AlertDialog.Builder(this).setTitle("Deixar a central rápida")
                .setItems(op, (d, i) -> {
                    if (i == 2) new AlertDialog.Builder(this).setTitle("Ajuste estes itens")
                            .setMessage("• Escala de animação da janela: 0,5x\n• Escala de transição: 0,5x\n"
                                    + "• Escala de duração do Animator: 0,5x\n• Limite de processos em segundo plano: no máximo 2")
                            .setPositiveButton("Abrir", (x, y) -> abrir(new Intent(acoes[2]))).show();
                    else abrir(new Intent(acoes[i]));
                }).show();
    }

    // ---------- GPS e mapa ----------

    private void abrirNavegacao() {
        abrir(Intent.createChooser(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=")), "Navegar com"));
    }

    private void iniciarGps() {
        if (mapa.pausado) return;
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            Location ultima = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (ultima != null) mapa.posicao(ultima);
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000, 5, this);
        } catch (SecurityException | IllegalArgumentException e) { /* sem permissão ou sem GPS */ }
    }

    @Override public void onLocationChanged(Location l) { if (!mapa.pausado) mapa.posicao(l); }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
    @Override public void onStatusChanged(String p, int st, Bundle b) { }

    /** Mapa leve: blocos do OpenStreetMap, carro no centro, norte para cima. */
    private class MapaView extends View {
        private static final int Z = 16;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint escuro = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final LruCache<String, Bitmap> cache = new LruCache<>(16);
        private final Set<String> baixando = Collections.newSetFromMap(new ConcurrentHashMap<>());
        private final Map<String, Long> falhas = new ConcurrentHashMap<>();
        private ExecutorService rede;
        boolean pausado;
        private Location local;
        private float rumo;

        MapaView(Context c) {
            super(c);
            escuro.setColorFilter(new ColorMatrixColorFilter(new float[]{
                    -0.7f, 0, 0, 0, 190, 0, -0.7f, 0, 0, 200, 0, 0, -0.7f, 0, 210, 0, 0, 0, 1, 0}));
            setClipToOutline(true);
            setBackground(fundo(0xFF0B161C, 22));
        }

        /** Encerra downloads e descarta as imagens do mapa. */
        void soltar() {
            if (rede != null) rede.shutdownNow();
            rede = null;
            baixando.clear();
            cache.evictAll();
        }

        void posicao(Location l) {
            local = l;
            if (l.hasBearing()) rumo = l.getBearing();
            invalidate();
        }

        private void baixar(String chave) {
            Long falhou = falhas.get(chave);
            if (falhou != null && SystemClock.elapsedRealtime() - falhou < 30000) return;
            if (!baixando.add(chave)) return;
            if (rede == null) rede = Executors.newSingleThreadExecutor();
            rede.execute(() -> {
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(
                            "https://tile.openstreetmap.org/" + chave + ".png").openConnection();
                    c.setRequestProperty("User-Agent", "CentralCarro/1.0 (br.central)");
                    c.setConnectTimeout(5000);
                    c.setReadTimeout(5000);
                    try (InputStream in = c.getInputStream()) {
                        BitmapFactory.Options leve = new BitmapFactory.Options();
                        leve.inPreferredConfig = Bitmap.Config.RGB_565;
                        Bitmap b = BitmapFactory.decodeStream(in, null, leve);
                        if (b != null) cache.put(chave, b);
                    }
                } catch (Exception e) {
                    falhas.put(chave, SystemClock.elapsedRealtime());
                }
                baixando.remove(chave);
                postInvalidate();
            });
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h * 0.6f;
            if (pausado) {
                p.setColor(0xFFB7C7CC);
                p.setTextAlign(Paint.Align.CENTER);
                p.setTextSize(px(26));
                c.drawText("Mapa pausado", cx, h / 2f, p);
                return;
            }
            if (local != null) {
                int n = 1 << Z;
                double lat = Math.toRadians(local.getLatitude());
                double x = (local.getLongitude() + 180) / 360 * n;
                double y = (1 - Math.log(Math.tan(lat) + 1 / Math.cos(lat)) / Math.PI) / 2 * n;
                float t = 256 * Math.max(1f, s);
                for (int tx = (int) Math.floor(x - cx / t); tx <= x + (w - cx) / t; tx++) {
                    for (int ty = (int) Math.floor(y - cy / t); ty <= y + (h - cy) / t; ty++) {
                        String chave = Z + "/" + tx + "/" + ty;
                        Bitmap b = cache.get(chave);
                        float esq = (float) (cx + (tx - x) * t), cima = (float) (cy + (ty - y) * t);
                        if (b != null) c.drawBitmap(b, null, new RectF(esq, cima, esq + t + 1, cima + t + 1), escuro);
                        else baixar(chave);
                    }
                }
            }
            desenharCarro(c, cx, cy);

            float kmh = local != null && local.hasSpeed() ? local.getSpeed() * 3.6f : 0;
            p.setColor(0xFF05090C);
            c.drawCircle(px(66), h - px(66), px(52), p);
            p.setColor(Color.WHITE);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextSize(px(38));
            c.drawText(String.valueOf(Math.round(kmh)), px(66), h - px(62), p);
            p.setTextSize(px(16));
            c.drawText("km/h", px(66), h - px(38), p);
            p.setTextSize(px(18));
            c.drawText(local == null ? "Aguardando GPS…" : "Toque no mapa para navegar", cx, px(30), p);
            p.setTextAlign(Paint.Align.RIGHT);
            p.setTextSize(px(12));
            c.drawText("© OpenStreetMap", w - px(12), h - px(10), p);
        }

        private void desenharCarro(Canvas c, float cx, float cy) {
            c.save();
            c.translate(cx, cy);
            c.rotate(rumo);
            c.scale(s, s);
            p.setColor(0x332BD4FF);
            c.drawCircle(0, 0, 68, p);
            p.setColor(0xFFEEF4F6);
            c.drawRoundRect(new RectF(-29, -52, 29, 52), 20, 20, p);
            p.setColor(0xFF17303A);
            c.drawRoundRect(new RectF(-20, -30, 20, -6), 8, 8, p);
            c.drawRoundRect(new RectF(-19, 24, 19, 42), 8, 8, p);
            p.setColor(0xFFFF3B30);
            c.drawRect(-23, 47, -10, 52, p);
            c.drawRect(10, 47, 23, 52, p);
            c.restore();
        }
    }
}
