# Battery Mode Checker

Aplicativo Android de teste para consultar e gerenciar três perfis de bateria por app: **Sem restrições**, **Otimizado** e **Restrito**, com autorização via **Shizuku**.

## Download e instalação

Baixe o APK em [Releases](https://github.com/stephansantos250-spec/Baterry/releases/latest). Android 9 ou superior. Para atualizar uma instalação existente, instale por cima sem desinstalar ou limpar os dados.

A versão 0.4.0 inclui verificação de novas Releases públicas ao abrir o app, com intervalo de seis horas, e consulta manual em **⋮ → Buscar atualização do app**. Quando houver uma versão com código maior, aparece **Atualizar**. O Android sempre pede confirmação para instalar; não há instalação silenciosa.

## Atenção

- Shizuku é necessário para alterar os modos de bateria, mas não para consultar as atualizações do aplicativo.
- Os perfis combinam AppOps e Doze; podem diferir das opções de cada fabricante.
- Restrições podem atrasar notificações, alarmes e sincronizações. Evite apps essenciais.
- Use **Restaurar estado anterior** antes de desinstalar ou apagar os dados.
- É um MVP para testes: o comportamento real e a instalação pelo próprio app ainda precisam ser validados no aparelho.

O código-fonte e as instruções de publicação acompanham o kit público na Release. A chave privada de assinatura não faz parte dos arquivos públicos e nunca deve ser enviada a este repositório.

## Prévia Android em desenvolvimento

O código experimental focado em bateria está em [battery-android](battery-android/). Consulte [as limitações e instruções de teste](battery-android/LEIA-ME-PREVIA.md) antes de instalar ou modificar configurações de outros aplicativos. A prévia não é uma release final e não teve 60 fps verificados em aparelho.
