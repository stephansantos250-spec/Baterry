# Battery — prévia de desenvolvimento

Esta é uma versão de teste, não uma versão final nem uma cópia fiel do Figma.

## O que está incluído
- Tela inicial para bateria, RAM, armazenamento e temperaturas de CPU/GPU quando sensores identificáveis estiverem acessíveis. A leitura térmica é aproximada e depende do aparelho; caso contrário mostra “Indisponível”.
- A navegação principal é Bateria, Aplicativos e Ajustes. A antiga tela de segurança não está registrada como atividade acessível nesta prévia; parte do código legado permanece no projeto.
- Gerenciamento existente por Shizuku, com confirmação e opção de restaurar o estado anterior. A opção Restrito nesta cópia não apaga dados nem força a parada.
- A leitura de aplicativos já usa uma thread de trabalho; atualizações da lista foram agrupadas em lotes de 20. A leitura térmica também roda fora da thread da interface. Isso não constitui medição ou garantia de 60 fps.
- A verificação automática de atualizações do aplicativo foi desativada nesta prévia.

## Limitações importantes
- O projeto ainda não integra o mecanismo Liquid Glass do arquivo enviado. O ajuste “Vidro ilustrativo” é um gradiente estático, sem refração.
- O modo claro, a lista completa de idiomas, as traduções e a fidelidade completa ao Figma ainda não foram implementados.
- Não foi possível testar em um aparelho ou emulador Android nem medir quadros por segundo, consumo, aquecimento, compatibilidade dos sensores ou funcionamento do Shizuku. Teste primeiro em um aparelho secundário.
- O APK é uma compilação de depuração, assinada com chave de teste, com identificador próprio `com.salatiel.batteryguard.batterypreview`. Não é uma atualização assinada do app original.
- Ao autorizar o Shizuku, alterações confirmadas de bateria afetam aplicativos reais do aparelho e podem atrasar notificações. Restaure os modos antes de desinstalar esta prévia; alterações podem persistir após a desinstalação. A restauração só conhece estados salvos por esta instalação.

## Compilar
Usar JDK 17, Android SDK Platform 35 e build tools Android, com acesso aos repositórios Gradle/Google Maven:

```sh
sh ./gradlew assembleDebug
```

Os recursos binários legados e o Gradle wrapper são armazenados em `encoded-assets` e restaurados automaticamente no primeiro build. No Windows, execute `gradlew.bat assembleDebug` (PowerShell necessário).

O APK estará em `app/build/outputs/apk/debug/app-debug.apk`.

## Testes executados
Foram executados 61 testes automatizados selecionados (BatteryHomeActivityTest, TemperatureReaderTest, BatteryStateTest, BatteryTransactionTest e AppPolicyTest), todos aprovados. O restante da suíte, incluindo testes legados da navegação de segurança, não foi validado para esta nova estrutura. Testes automatizados não substituem testes no aparelho.
