# App Mazive (Android)

Este é só o app. O GitHub compila-o por ti: não precisas de instalar nada.

1. Cria um repositório PRIVADO no GitHub (por exemplo `mazive-app`).
2. Cria o ficheiro `.github/workflows/build-apk.yml` com o comando que te enviei (Add file > Create new file).
3. Envia este `.zip` para a raiz do repositório (Add file > Upload files).
4. Em 3 a 5 minutos o app aparece em **Releases** (lado direito do repositório): descarrega o `mazive.apk` e instala.

Opcional: Settings > Secrets and variables > Actions > Variables > `NUVEM_URL` = endereço da tua nuvem (o app já vem preenchido).
A chave de assinatura vai no projeto (`app/mazive.keystore`): cada versão instala por cima da anterior.
