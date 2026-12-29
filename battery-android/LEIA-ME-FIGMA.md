# Battery — trabalho em andamento a partir do Figma

**Não é a versão completa pedida.** Esta ramificação é uma etapa de desenvolvimento e não substitui a versão principal.

## Implementado nesta etapa
- Painel de bateria com indicador circular atualizado pelos dados do Android, informação de bateria, RAM, armazenamento e temperaturas de CPU/GPU quando o sistema permitir.
- Fundo e ícone obtidos do Figma. O painel pode usar o Liquid Glass original do arquivo enviado: biblioteca compilada da revisão `09006632f03cd07eb5341a27b16175eee0fcd1ab` de [QWEA0/Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android/tree/09006632f03cd07eb5341a27b16175eee0fcd1ab). A licença MIT acompanha o projeto e o APK.
- Os modos de bateria por aplicativo usam o gerenciador Shizuku existente, com revisão e confirmação. A opção Restrito desta cópia não apaga dados nem força parada.

## Ainda não concluído
- As demais telas e estados ainda não reproduzem integralmente o Figma. O tema claro, as prévias de temas e os idiomas da imagem não estão implementados. A área de aplicativos ainda usa a interface anterior.
- O desempenho, a refração e os sensores não foram verificados em um aparelho físico; 60 fps não é garantido. Leitura térmica varia por aparelho.
- APK de depuração, com assinatura de teste e pacote independente `com.salatiel.batteryguard.figmateste`. Não atualiza as instalações anteriores. Alterações realizadas com Shizuku afetam apps reais e podem afetar notificações; restaure as alterações por esta instalação antes de desinstalá-la.

## Compilação e validação
JDK 17 e Android SDK Platform 36 são necessários. A biblioteca em `app/libs/liquidglass-original.aar` foi construída a partir do código original mencionado acima.

```sh
sh ./gradlew assembleDebug
```

Foram aprovados 62 testes automatizados selecionados; a suíte completa não foi verificada. Testes automatizados não substituem testes em aparelho real.
