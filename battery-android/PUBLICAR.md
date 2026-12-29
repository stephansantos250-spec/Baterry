# Publicar atualizações — stephansantos250-spec/Baterry

## O que está pronto e o que ainda falta

O APK 0.5.0 aponta para o repositório. A Release v0.4.0 já está publicada, e o kit desta versão contém o APK 0.5.0 com seus metadados. O código-fonte e o workflow estão no kit: não confunda o ZIP com código já instalado na raiz do GitHub. GitHub Actions e Secrets ainda não foram configurados pelo agente.
O endereço de leitura é:

`https://api.github.com/repos/stephansantos250-spec/Baterry/releases/latest`

São lidas somente Releases públicas, estáveis e publicadas, nunca drafts ou prereleases.

## Caminho simples: publicar os arquivos já entregues

1. Se ainda usa 0.3.0 ou anterior, instale o APK atual manualmente por cima do anterior, sem apagar dados. Se já usa 0.4.0, poderá atualizar pelo app após a publicação.
2. O repositório já possui commit inicial; não precisa criar outro para anexar assets. O kit público inclui código-fonte separado.
3. Em **Releases → Draft a new release**, crie a tag `v0.5.0` apontando para main.
4. Anexe os **dois arquivos da pasta `release/`** do kit:
   - `Battery-Mode-Checker-0.5.0-teste.apk`
   - `update.json`
5. Publique como Release estável e mais recente. Não deixe como draft/prerelease. O próprio kit público pode ser um terceiro asset opcional; a chave privada nunca pode ser anexada.
6. Na 0.4.0, use **⋮ → Buscar atualização do app**. Deve aparecer a atualização para 0.5.0. Se já estiver na 0.5.0, o resultado esperado é “Aplicativo atualizado”.
Para o cartão de atualização aparecer depois disso, a próxima Release precisa conter um APK real com `versionCode` maior, assinado com a mesma chave, e um novo `update.json` calculado para esse exato APK. **Não altere apenas o número no JSON:** o aplicativo confere os dados do arquivo APK.

## Gerar próximas versões

1. Edite `app/build.gradle`: aumente `versionCode` (por exemplo 5 → 6) e `versionName` (por exemplo 0.5.0 → 0.6.0).
2. Compile `assembleRelease` usando a chave original. Uma chave nova não será aceita pelo app nem pelo Android como atualização do mesmo pacote.
3. Gere `update.json` a partir do APK final, sem editá-lo depois:

```sh
python3 scripts/make_update.py --apk Battery-Mode-Checker.apk --aapt "$ANDROID_HOME/build-tools/35.0.0/aapt" --output update.json --tag v0.6.0
```

4. Crie a Release estável `v0.6.0` e envie o APK junto com esse JSON. O nome do APK deve ser exatamente o indicado no campo `apkAsset`.

O manifesto inclui `packageName`, `versionCode`, `versionName`, `minSdk`, `apkAsset`, `apkSize` e `sha256`. As URLs são obtidas dos assets da Release e limitadas ao repositório configurado. O download só aceita HTTPS e os hosts esperados do GitHub/CDN; não há tokens ou login no app.

## Opcional: automatizar a publicação pelo GitHub Actions

O código contém `.github/workflows/release.yml`. Para utilizá-lo, envie os arquivos de dentro de `codigo-fonte/` para a raiz do repositório (não o ZIP e não uma pasta adicional). Exemplo em seu computador, com autenticação GitHub já configurada:

```sh
git init -b main
git add .
git commit -m "Adicionar Battery Mode Checker com atualizador"
git remote add origin https://github.com/stephansantos250-spec/Baterry.git
git push -u origin main
```

Antes de executar o workflow, configure os quatro **Repository Secrets** em Settings → Secrets and variables → Actions:

- `BMC_KEYSTORE_BASE64`: base64 do arquivo privado `assinatura-original.keystore`.
- `BMC_STORE_PASSWORD`: senha do keystore informada no arquivo privado de instruções.
- `BMC_KEY_ALIAS`: alias informado nas instruções privadas.
- `BMC_KEY_PASSWORD`: senha da chave informada nas instruções privadas.

Gere o base64 em um arquivo local, sem publicá-lo ou enviá-lo em chat:

```sh
base64 < assinatura-original.keystore | tr -d '\n' > chave-base64.txt
```

Copie o conteúdo desse arquivo **apenas** para o campo do GitHub Secret. Depois remova a cópia de texto local que não precisar. Nunca crie `chave-base64.txt` dentro da árvore pública do projeto.

O workflow pode ser executado manualmente informando a tag igual a `v` + `versionName`, ou por push de uma tag `v*`. Ele compila, testa, gera os metadados e cria um draft com os dois assets antes de torná-lo público. Não sobrescreve uma Release existente. O workflow foi preparado, mas **não foi executado no GitHub nesta entrega**.

## Segurança e backup da chave

O ZIP `CHAVE-PRIVADA-NAO-PUBLICAR.zip` é separado do kit público. Guarde-o como segredo e faça backup seguro. Não envie esse ZIP, seu keystore ou seu base64 para Code, Releases, Issues, comentários ou mensagens públicas. A senha não torna seguro publicar a chave privada.

Se perder a chave, não será possível criar atualizações compatíveis com estas instalações sem uma estratégia de migração diferente. A chave não deve ser substituída casualmente. Antes de desinstalar/limpar dados, restaure as restrições salvas no app.

## Limites

A consulta automática ocorre apenas com o app aberto, com intervalo mínimo de seis horas entre tentativas. Não há atualização silenciosa, notificação push ou manutenção contínua em segundo plano. Downloads dependem de internet, limites do GitHub, fonte de instalação autorizada e confirmação do Android. O fluxo de instalação completo ainda precisa de teste em um celular real.
