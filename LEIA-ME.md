# Central Carro: como gerar o APK e instalar pelo pendrive

## 1. Gerar o APK (grátis, pelo navegador)

1. Crie uma conta em github.com e um repositório novo, marcando **Add a README file**.
2. Em **Add file > Upload files**, envie: `MainActivity.java`, `AndroidManifest.xml`, `build.gradle`, `settings.gradle`. Clique em **Commit changes**.
3. Em **Add file > Create new file**, no nome digite exatamente `.github/workflows/build.yml`, cole o conteúdo do arquivo `build.yml` e clique em **Commit changes**.
4. Abra a aba **Actions** e espere o "Gerar APK" ficar verde.
5. Abra essa execução, baixe **CentralCarro-APK** e extraia o ZIP. O APK está dentro.

Se ficar vermelho, copie a mensagem de erro e envie para o Claude.

## 2. Instalar pelo pendrive

1. Copie o APK para o pendrive e conecte na central.
2. Abra o gerenciador de arquivos da central e toque no APK.
3. Se aparecer o bloqueio, permita **Instalar apps desconhecidos** (ou **Fontes desconhecidas**).
4. Abra o app **Central Carro**.

Faça tudo com o carro parado.

## 3. Primeira abertura

1. Aparece a lista de apps. Marque os que quer excluir e toque em **Continuar**. Confira os nomes antes: excluir um app pode apagar os dados dele.
2. Permita a localização (mapa e velocidade).
3. Toque em **Otimizar > 1** e escolha Central Carro como tela inicial.
4. **Otimizar > 2** e **3**: ative as opções do desenvolvedor, ponha as três animações em 0,5x e o limite de processos em 2.
5. Toque no cartão **Rádio** para escolher o app da rádio. Segure **Música**, **Vídeo** ou **YouTube** para trocar o app de cada botão.
6. No Spotify, ative **Status de transmissão do dispositivo** (nas configurações) para aparecer o nome da música.

## Versão 1.2 (SOARFLY JKF0055, Android 15, 7 polegadas)

- Uma fonte por vez: ao ligar uma, o app pausa a que estava tocando.
- **Pausar mapa** desliga o GPS do app, para os downloads e apaga as imagens da memória.
- **≡ Próximas** mostra a fila do Spotify. Na primeira vez, ative o Central Carro em **Acesso a notificações**. Se aparecer cinza ou "configuração restrita": Configurações > Apps > Central Carro > menu ⋮ > **Permitir configurações restritas**, e tente de novo.
- O Android 15 não deixa um app encerrar os outros. Para um app não rodar, exclua ou desative em **Limpar apps**, ou use **Forçar parada** nas configurações.

Para atualizar: no GitHub, envie de novo os arquivos alterados (MainActivity.java, AndroidManifest.xml, build.gradle), baixe o APK novo e, se não instalar por cima, desinstale o antigo antes.

## Para voltar ao que era

Em Configurações > Apps, escolha a tela inicial original como padrão, ou desinstale o Central Carro. Apps desativados podem ser reativados na mesma tela.

## Limites

- Não substitui o Android nem o firmware: é uma nova tela inicial por cima.
- O Android não deixa um app excluir outros sozinho nem mudar as animações. Por isso há confirmação em cada exclusão e os ajustes são manuais.
- A frequência da rádio não aparece: ela fica dentro do app do fabricante. Os botões ⏮ ⏭ podem não funcionar nele, ou comandar o Spotify se ele estiver ativo.
- O mapa precisa de internet e não calcula rota. Toque nele para abrir o Waze ou o Maps.
- O limite de processos costuma voltar ao padrão quando a central reinicia.
- Para instalar uma versão nova gerada depois, talvez seja preciso desinstalar a anterior.
