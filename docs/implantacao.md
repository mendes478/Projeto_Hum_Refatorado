# Implantação

Como subir o HUM Comunicação num servidor com Docker, configurar as chaves do Brevo e da InChats e deixar o
sistema acessível pela internet.

## 1. Subir o sistema

Precisa de Docker com Docker Compose (Linux, ou Windows/macOS com Docker Desktop).

```bash
cp .env.example .env
```

Preencha o `.env` (seções 2 a 4) e suba:

```bash
docker compose up -d --build
```

Na primeira subida o DB2 leva alguns minutos: espere aparecer `Setup has completed` em `docker logs hum_db2`. O sistema
fica em `http://<servidor>:8080`, com a conta de `HUM_ADMIN_EMAIL`/`HUM_ADMIN_SENHA`.

Depois de mudar o `.env`, rode `docker compose up -d` para o app usar os valores novos.

## 2. Chaves das integrações

Sem chave, o canal fica simulado: o envio é registrado, mas nada sai. Depois de configurar, teste cada canal no botão
**Testar** da tela Início.

### Brevo (e-mail)

O sistema manda cada e-mail pela API do Brevo, um por destinatário, e a cada 10 minutos busca no Brevo as aberturas,
os cliques e os e-mails não entregues.

1. No Brevo, abra **SMTP e API → Chaves de API** e gere uma chave. Ela começa com `xkeysib-` e só aparece uma vez:
   coloque em `HUM_BREVO_API_KEY`. A chave SMTP (`xsmtpsib-`) não serve.
2. Em **Remetentes**, cadastre e confirme o e-mail que vai enviar: coloque em `HUM_BREVO_REMETENTE_EMAIL` (e o nome
   em `HUM_BREVO_REMETENTE_NOME`).
3. O plano gratuito envia 300 e-mails por dia (`HUM_COTA_DIARIA_EMAIL`, mostrado no Início).
4. Se o Brevo recusar com "unrecognised IP address", autorize o IP do servidor em **Segurança → IPs autorizados**.

### InChats (WhatsApp)

O sistema chama a API MCP da InChats (ZapSac), uma mensagem por contato: `send_text_message` para texto e
`send_media_url_message` quando a campanha tem imagem.

1. No painel da InChats, conecte o número de WhatsApp do HUM. Sem número conectado, o envio falha com
   `CHANNEL_NOT_CONNECTED`.
2. Na área de integração MCP do painel, gere um token (começa com `mcp_`) e coloque em `HUM_INCHATS_TOKEN`.
3. Falha com `SERVICE_WINDOW_CLOSED` quer dizer que o número está na API oficial do WhatsApp, que só aceita mensagem
   livre para quem falou com o número do HUM nas últimas 24 horas.
4. A imagem no topo da mensagem só vai com `HUM_URL_BASE` público (seção 3); sem ele, sai só o texto.

## 3. Endereço público (`HUM_URL_BASE`)

Quem recebe as mensagens abre o sistema pela internet: o link de descadastro, os links rastreados, a versão web da
newsletter, as imagens do e-mail e do WhatsApp e o link de redefinição de senha usam `HUM_URL_BASE`. Esses links
ficam gravados nas mensagens enviadas, então **o endereço não pode mudar** depois que os envios começarem.

### Para testar: túnel rápido

O túnel da Cloudflare cria um endereço `https://….trycloudflare.com` que leva até o app, sem conta e sem abrir portas
no servidor. O endereço muda a cada vez que o túnel sobe, por isso serve só para testes.

```bash
bash scripts/tunel.sh
```

No Windows, pelo PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\tunel.ps1
```

O script sobe o túnel, grava o endereço em `HUM_URL_BASE` no `.env`, recria o app e mostra o endereço. Para desligar:
`docker compose --profile tunel stop tunel` e volte `HUM_URL_BASE` ao valor anterior.

### Para produção: endereço fixo

Use uma das opções:

- **Domínio do HUM:** a TI publica um endereço com HTTPS (por exemplo, um proxy reverso) que encaminha para a porta 8080
  do servidor. Esse endereço vai em `HUM_URL_BASE`.
- **Túnel fixo da Cloudflare:** precisa de uma conta Cloudflare com um domínio. No painel Zero Trust, em
  **Networks → Tunnels**, crie um túnel do tipo cloudflared, copie o token para `HUM_TUNEL_TOKEN` e adicione um hostname
  público (por exemplo `comunicacao.<domínio>`) apontando para `http://site:8080`. Coloque `https://<esse hostname>` em
  `HUM_URL_BASE` e suba com:

  ```bash
  docker compose --profile tunel-fixo up -d
  ```

  Esse túnel volta sozinho quando o Docker reinicia.

## 4. Segurança e banco

- Antes da primeira subida, defina `HUM_ADMIN_SENHA` (sem ela, a conta inicial usa `hum@2026` e o sistema avisa no sino
  de notificações) e `HUM_DB_SENHA` (padrão `senha123`). A conta inicial só é criada quando não existe nenhuma; depois
  disso, troque a senha pelo menu da conta.
- O `.env` guarda as chaves e nunca vai para o Git.
- Os dados ficam no volume `db2_data` do compose (`docker volume ls`). Faça backup dele: `docker compose down -v`
  apaga o banco.
- A porta 50000 do DB2 só aceita conexões da própria máquina; o app fala com o banco pela rede interna do compose.
- Para usar um DB2 que o HUM já tem, em vez do que vem no compose, defina `HUM_DB_URL`, `HUM_DB_USUARIO` e
  `HUM_DB_SENHA` no `.env` e suba só o app: `docker compose up -d --build --no-deps site`. As tabelas são criadas na primeira
  subida.
- O app e o banco voltam sozinhos quando o servidor reinicia, desde que o Docker inicie com o sistema (no Docker
  Desktop, marque "Start Docker Desktop when you sign in"). Se estiver usando o túnel rápido, rode o script de novo.

## 5. Ajustes no código

Nenhum: tudo é configurado no `.env`. A única exceção: se a conta da InChats do HUM usar outro endereço de API, troque a
constante `API` em `src/main/java/com/empresa/humcomunicacao/integracao/InChats.java` e suba de novo com
`docker compose up -d --build`.
