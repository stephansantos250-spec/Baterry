# Versão 0.18.3 — restrição com limpeza de dados

**Atenção: funcionalidade ainda não validada em aparelho físico.** No modo Restrito, após a revisão e confirmação digitando APAGAR, o app tenta forçar a parada, apagar permanentemente os dados locais de cada app selecionado, aplicar AppOps/Doze e forçar nova parada. Restaurar recupera somente configurações de bateria, não os dados. O Android pode reiniciar processos; falhas parciais ou interrupções precisam ser verificadas antes de repetir. A operação é bloqueada para apps do sistema e apps protegidos; a proteção é parcial. Exige Shizuku.

A chave de assinatura da versão anterior não está disponível neste ambiente. O APK debug desta versão tem pacote independente `com.salatiel.batteryguard.lote.teste.apagar` e não atualiza a versão 0.18.2. Os históricos de restauração são independentes. Restaure as alterações em cada instalação antes de removê-la ou limpar seus dados.

## Base da versão 0.18.2

Baseada no código-fonte público da 0.16.0, não no código completo da 0.17.0. Reutiliza as linhas da lista e armazena temporariamente ícones e estados, além de agrupar atualizações visuais durante a leitura. O ganho real depende do aparelho e ainda precisa ser medido em celular. Esta versão usa o nome e o ícone extraídos da 0.17.0 e adiciona caixas de seleção na aba Bateria e um painel para escolher Sem restrições, Otimizado ou Restrito. Cada modo inclui Saiba mais com explicações sobre efeito, momento de ação, cuidados e como desfazer. A seleção persiste ao mudar busca e filtros; a confirmação lista todos os pacotes selecionados. O aplicativo exige Shizuku, salva o estado anterior antes de cada mudança e relata individualmente as falhas. Apps protegidos não podem ser selecionados e isenções fixas do sistema impedem modos incompatíveis. Mantenha a tela aberta até o fim; após interrupção confira os estados antes de repetir.

Foram reproduzidos de forma aproximada ajustes anunciados para 0.17.0: o serviço Shizuku tenta permanecer ativo ao sair da tela e reconectar; Configurações abre diretamente a escolha de tema. Não é uma reconstrução idêntica do APK 0.17.0 e exige validação em aparelho físico. O APK debug anterior usava o pacote separado com.salatiel.batteryguard.lote.teste e pode ser instalado ao lado da versão atual; o atualizador está desativado nessa cópia. Seus históricos de restauração são independentes, mas as mudanças afetam o mesmo Android. Restaure no app de teste suas alterações antes de desinstalá-lo ou limpar seus dados. Uma release para substituir a instalação existente precisa da chave de assinatura correspondente. Restrições podem afetar notificações e componentes de sistema. Não envie chaves privadas ao repositório.

---

# Battery Mode Checker 0.16.0 — desenvolvimento

Aplicativo Android 9+ com gestão de bateria via Shizuku e um motor próprio de verificação estática **experimental** na aba Segurança. Ele executa localmente, sem Avast ou outro aplicativo externo.

## Como funciona o antivírus

- **Verificar aplicativos:** analisa os APKs base e splits acessíveis dos aplicativos instalados e mostra achados, verificações parciais e arquivos não lidos. Um botão abre as configurações do Android para o usuário revisar um app encontrado.
- **Verificar um arquivo:** o seletor do Android permite escolher um arquivo. Uma cópia temporária privada é usada para análise; o app tenta apagá-la ao concluir; se o processo for interrompido, resíduos são apagados na próxima abertura da aba ou podem ser removidos pela limpeza de cache.
- **SHA-256:** o arquivo inteiro é comparado com 835 hashes de amostras históricas selecionadas do MH-100K, três amostras Cerberus publicadas pela Unit 42 e o teste inofensivo EICAR. As correspondências são indicadores para revisão; não são prova independente de infecção.
- **Análise de conteúdo de ZIP/APK:** o motor lê entradas sem extraí-las para o sistema de arquivos. Ele identifica o marcador de teste EICAR em entradas e uma combinação específica de três strings em um mesmo `classes*.dex`, observada em uma amostra Cerberus. Essa regra é um indicador que pode gerar falso positivo, não um diagnóstico conclusivo. Não há análise recursiva de arquivos compactados.
- **Importação:** um arquivo UTF-8 pode adicionar até 10.000 hashes SHA-256 (um por linha, descrição opcional após espaço; máximo de 1 MiB). A importação substitui somente a lista importada anterior. Use fontes confiáveis: uma lista errada gera alertas falsos.
- Nenhum arquivo é automaticamente apagado ou colocado em quarentena. Não há execução de código suspeito, IA treinada, verificação na nuvem ou proteção em tempo real. Entropia é somente informativa.

### Limites e aviso de segurança

**Ausência de achados não significa que o dispositivo esteja seguro.** A base histórica é pequena e desatualizada: não detecta todas as variantes nem ameaças novas. A regra de conteúdo cobre apenas um padrão específico e pode falhar em casos reais. Sem avaliação independente de eficácia, este protótipo não substitui um antivírus de produção.

Cada arquivo está limitado a 256 MiB. Para evitar consumo excessivo, cada ZIP/APK é limitado a 2.000 entradas, 32 MiB por entrada e 64 MiB descompactados no total. Arquivos ilegíveis, inválidos ou limites atingidos aparecem como falhas ou análise parcial; não são considerados verificados por completo. A leitura de APKs instalados depende de visibilidade e permissões do Android, e não inclui dados privados de outros apps nem necessariamente outros perfis.

### Fontes da base

- **MH-100K:** Bragança, Rocha, Barcellos, Souto, Kreutz e Feitosa, *Android malware detection with MH-100K*, Data in Brief 51, 109750 (2023), [repositório](https://github.com/Malware-Hunter/MH-100K-dataset), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Subconjunto modificado: hashes com `CLASS=1`, `vt_detection >= 10`, `VT_Malware_Deteccao >= 10` e `AZ_Malware_Deteccao >= 10`, normalizados, deduplicados e ordenados. O dataset é histórico (2010–2022), e algumas linhas apresentam divergência entre classe e contagem; a seleção conservadora não implica validação independente. Atribuição, commit e hash do arquivo-fonte em `app/src/main/assets/signatures/MH100K-ATTRIBUTION.txt`; geração reproduzível com `scripts/extract_mh100k.py`.
- **Cerberus:** [Palo Alto Networks Unit 42 (2023)](https://unit42.paloaltonetworks.com/hooking-framework-in-sandbox-to-analyze-android-apk/), três hashes específicos e três strings relatadas para uma amostra.
- **EICAR:** [arquivo de teste oficial](https://www.eicar.org/download-anti-malware-testfile/), inofensivo.

## Interface, limpeza e bateria

A dock flutuante tem apenas os ícones de Bateria e Antivírus; toque para alternar. A aba atual é destacada e os nomes permanecem acessíveis aos leitores de tela. Ao deslizar para cima, ela se oculta; ao deslizar de volta, reaparece. Ao trocar de aba durante uma verificação, o app pede confirmação antes de interrompê-la.

A aba Segurança usa fundo preto, esfera azul adaptada da imagem fornecida pelo usuário e cartões em duas colunas. A esfera mostra apenas o estado real ou a quantidade de arquivos lidos; não há pontuação de segurança fictícia. O botão no topo permite trocar o tema e consultar as fontes. Ao abrir a aba Segurança, a faixa azul começa a girar automaticamente ao redor da esfera em um ciclo de aproximadamente três segundos, adaptado do vídeo fornecido. A animação é decorativa e não inicia uma verificação. Os números exibidos continuam sendo os dados reais da verificação, não uma pontuação de segurança. A animação é pausada em segundo plano ou fora da tela e respeita a desativação de animações do Android.

Material Design 3 ou Liquid Glass estilizado (gradientes e bordas, sem desfoque real), selecionável em Segurança → Tema. A aba de limpeza atua somente no cache do próprio app, após confirmação, e preserva atualizações. Já o modo Restrito da aba Bateria pode apagar dados de outros apps após confirmação explícita via Shizuku. O gerenciamento de bateria usa Shizuku, AppOps e Doze; pode diferir da tela do fabricante. Restrições podem atrasar notificações e alarmes. Restaure estados salvos antes de desinstalar ou limpar dados.

## Ferramentas inspiradas no vídeo

O botão **Otimizar** na esfera abre uma tela de revisão com animação e opções de segurança do sistema, limpeza de cache e verificação local. Nenhuma alteração ou limpeza é feita automaticamente.

- **Limpeza:** ao abrir, analisa o cache deste app com esfera animada e opção de parar; apresenta o tamanho encontrado, seleção e botão de limpar. A limpeza exige confirmação e preserva os arquivos de atualização. Os caches e dados privados dos outros apps não são acessíveis.
- **Verificar segurança:** exibe uma tela inspirada no vídeo, com esfera verde animada, progresso dos aplicativos processados, estado real e cancelamento; 100% é progresso, não nota de segurança; não verifica ambientes de pagamento ou privacidade como o aplicativo do vídeo.
- **Bateria:** o cartão da aba Segurança solicita ao Android a abertura da tela de bateria do sistema (incluindo a interface do fabricante, quando disponível). Se não houver uma tela compatível, oferece abrir as configurações gerais. A aba Bateria na dock mantém a gestão de modos por aplicativo via Shizuku.
- **Otimizar velocidade:** mostra memória disponível, esfera decorativa animada e atalhos para ajustes de apps e bateria; não encerra processos de outros apps nem promete acelerar o telefone.
- **Gerenciar apps:** mostra uma lista pesquisável dos aplicativos visíveis; toque em um app para abrir os detalhes do Android. O usuário controla alterações e desinstalação no sistema.
- **Limpeza profunda:** mostra espaço ocupado e disponível do armazenamento interno, quando disponível, e permite selecionar individualmente um APK, foto, vídeo ou outro arquivo e pedir sua exclusão após confirmação, quando o provedor permitir; oferece atalhos para gestão de apps e dados. A revisão de arquivos grandes é manual, não uma busca automática. Limpeza de WhatsApp e Facebook abre as informações do respectivo app, quando instalado.
- **Recursos comuns e populares:** atalhos para limpeza, seleção de fotos e APKs, WhatsApp, Facebook, privacidade e recursos do fabricante. O medidor de rede mostra as variações dos contadores de tráfego do aparelho, quando disponíveis; não mede a velocidade contratada. Segundo espaço, lista de bloqueio, bloqueio de apps, dual apps, Game Turbo e início automático dependem do fabricante: há apenas uma explicação e acesso às configurações, sem simular o recurso.

A tela de limpeza e a de segurança não reproduzem verificações de arquivos obsoletos, resíduos, ambiente de pagamentos, privacidade ou processos de outros aplicativos mostradas no vídeo, pois o app não dispõe dos privilégios do sistema para realizar essas ações com segurança. Nenhum resultado é inventado. Recursos e atalhos variam conforme aparelho, fabricante e provedor de documentos.

## Compilar e instalar

Use JDK 17 e Android SDK 35: `./gradlew assembleDebug testDebugUnitTest lintDebug`. O APK debug tem chave de desenvolvimento e **não atualiza** uma instalação com outra assinatura. Para uma atualização instalável sobre a release original, é necessária a chave de assinatura original. Nunca envie essa chave ao repositório.

`PUBLICAR.md` e `VERIFICACAO.md` vieram do kit 0.5.0 e são históricos. Não há publicação automática desta versão. Consulte `APACHE-2.0.txt`, `SHIZUKU-LICENSE.txt` e os avisos de licença em `app/src/main/assets/`.
