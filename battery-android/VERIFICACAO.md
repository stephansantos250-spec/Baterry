# Verificação 0.5.0

- APK release assinado compilado, versionCode 5, pacote com.salatiel.batteryguard.
- Assinatura verificada e igual à 0.4.0 publicada, preservando a possibilidade de atualização sem apagar dados.
- 94 testes automatizados passaram: 0 falhas, 0 erros, 0 ignorados.
- Lint concluído: 0 erros, 17 avisos. QUERY_ALL_PACKAGES tem exceção pontual documentada; isso não é aprovação da Play Store.
- Seletor Instalados/Sistema/Todos persistido, classificação por flags Android, contagens e busca no escopo escolhido.
- Testes adicionais cobrem classificação, UIDs reservados/compartilhados, componentes conhecidos, leitura estrita de inventário, filtros, persistência e controles desabilitados para componentes protegidos.
- Interface nativa executada/renderizada em Robolectric/API 28 com dados sintéticos. Inspeção visual individual dos estados conectado 390/320, desconectado, busca vazia, aviso de atualização 390/320, categoria Sistema, componente protegido e Todos em 320 dp. Nenhuma fixture é enviada ao APK real.
- Consultas de bateria apenas da categoria selecionada. A seleção em si não altera modos nem aplica restrições em lote.
- Nenhuma nova permissão foi acrescentada nesta versão.

## Atualizador preservado

Testes cobrem metadados de Release estável, comparação numérica de versionCode, cache, URLs restritas ao repositório, rejeição de HTTP/outros repositórios/traversal codificado, formato/tamanho do APK, hash, download truncado e comparação dos identificadores de assinatura. A instalação final é confirmada e validada criptograficamente pelo Android.

A Release v0.4.0 já foi publicada e seus assets públicos foram verificados. O workflow de GitHub Actions continua apenas incluído no kit: não foi executado nem teve Secrets configurados.

## Limites da verificação

Não houve instalação em celular real/emulador completo, execução privilegiada real via Shizuku, confirmação das variações de fabricante, instalação real via PackageInstaller ou testes de componentes OEM. A política de proteção é conservadora e parcial: não garante identificar todos os apps essenciais. Alterar apps do sistema pode prejudicar o aparelho.

O serviço bloqueia componentes conhecidos, UIDs reservados e UIDs compartilhados antes de escrever. As proteções de apps padrão/desativados são verificadas ao carregar a lista na interface. Pacotes com UID compartilhado não recebem classificação por pacote. Formatos desconhecidos do inventário do Android bloqueiam a alteração.

O arquivo privado de assinatura permanece separado do kit público. Nenhum keystore ou segredo deve ser publicado.

SHA-256 do APK: `f800fd4ad8811fb3008f6db98a30d9d97dcd7c8d6c75af80544061884af6cb07`
