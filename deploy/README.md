# Deploying Twiggy Genie

One small Azure VM runs three containers:

```
internet --443--> caddy --> app (Spring Boot: UI, /api, /mcp) --> db (Postgres)
```

Only Caddy is reachable from outside. The app and the database talk over Docker's private network.

### Genie on Azure

The Azure app calls Amazon Bedrock over outbound HTTPS. For the tested model, set
`LLM_BASE_URL=https://bedrock-runtime.us-east-1.amazonaws.com/openai/v1` and
`LLM_MODEL=openai.gpt-oss-120b-1:0`. Set the price variables to match your account.
Before enabling chat, supply `LLM_API_KEY` through the deployment's secret configuration
and arrange rotation. The application reads this value at startup, so recreate the app
container when the key changes. Keep the local 45-minute test key and personal AWS login
off the VM. Verify chat again after rotation.

## 1. Create the VM

In the [Azure portal](https://portal.azure.com), choose **Create a resource > Virtual machine**.

| Setting | Value |
| --- | --- |
| Resource group | `twiggy-rg` (create new) |
| Name | `twiggy-vm` |
| Region | Central India (South India is fine too) |
| Image | Ubuntu Server 22.04 LTS, x64 Gen2 |
| Size | `Standard_B2s` (4 GiB), or `Standard_B1ms` (2 GiB) to save money |
| Authentication | SSH public key, username `azureuser` |
| Inbound ports | 22, 80, 443 |
| OS disk | Standard SSD, 30 GB |
| Auto-shutdown (Management tab) | **Off** |

**Which size?** Take B2s if your credit allows it. The VM also builds the app, and Java plus Postgres plus a Maven build is tight in 2 GiB. B1ms works with the swap file the setup script creates, but deploys are slower.

Download the private key when the portal offers it. You only get that chance once.

After the VM is created:

1. Open the VM's **Public IP address** resource. Make sure assignment is **Static** (Standard SKU addresses already are).
2. On the same page set the **DNS name label**, for example `twiggy-genie`. Your hostname becomes `twiggy-genie.centralindia.cloudapp.azure.com`. The label must be unused in that region.
3. Under **Networking**, edit the SSH rule (port 22) and set the source to **My IP address**. If your home IP changes later, update the rule.

If the portal refuses the region or size (student subscriptions have limits), pick another allowed region, or a similar 4 GiB x64 size such as `Standard_B2als_v2`.

### Same thing with the Azure CLI

Run these on your own machine after `az login`:

```bash
az group create --name twiggy-rg --location centralindia

az vm create --resource-group twiggy-rg --name twiggy-vm \
  --image Ubuntu2204 --size Standard_B2s \
  --admin-username azureuser --generate-ssh-keys \
  --public-ip-sku Standard --public-ip-address-allocation static \
  --public-ip-address-dns-name twiggy-genie \
  --os-disk-size-gb 30 --storage-sku StandardSSD_LRS \
  --nsg-rule NONE

MY_IP=$(curl -s https://api.ipify.org)
az network nsg rule create --resource-group twiggy-rg --nsg-name twiggy-vmNSG \
  --name ssh --priority 1000 --protocol Tcp --destination-port-ranges 22 \
  --source-address-prefixes "$MY_IP"
az network nsg rule create --resource-group twiggy-rg --nsg-name twiggy-vmNSG \
  --name web --priority 1010 --protocol '*' --destination-port-ranges 80 443
```

## 2. Set up the VM

Connect (use your own hostname):

```bash
ssh -i path/to/key.pem azureuser@twiggy-genie.centralindia.cloudapp.azure.com
```

Download and run the setup script:

```bash
curl -fsSLO https://raw.githubusercontent.com/sathwik7993/twiggy-genie/main/deploy/setup-vm.sh
bash setup-vm.sh
```

If the repository is private, that download and the clone will fail. Either make the repository public, or give the VM a read-only [deploy key](https://docs.github.com/en/authentication/connecting-to-github-with-ssh/managing-deploy-keys), copy the script over with `scp`, and run `bash setup-vm.sh git@github.com:sathwik7993/twiggy-genie.git`.

The script installs Docker, adds 2 GB of swap, turns on the firewall and automatic security updates, and clones the code to `~/twiggy-genie`. It is safe to run twice.

**Log out and SSH in again** so your user can run `docker` without `sudo`.

## 3. Configure and deploy

```bash
cd ~/twiggy-genie
cp -n .env.example .env
chmod 600 .env
openssl rand -base64 24    # copy the output, it is your database password
nano .env
```

Set these in `.env`:

- `POSTGRES_PASSWORD`: the password you just generated. Set it before the first deploy. Postgres only reads it when it creates the database.
- `DOMAIN`: your hostname, without `https://`.
- `ACME_EMAIL`: your email. Optional, but it gives Caddy a second certificate provider to fall back on.

Leave `DB_URL` as it is. The compose file points the app at the `db` container by itself.

Then:

```bash
bash deploy/deploy.sh
```

The first run takes several minutes because it downloads images and libraries. It ends by calling your health URL over HTTPS.

## 4. Check it works

Run these from your laptop, with your own hostname.

**Health**

```bash
DOMAIN=twiggy-genie.centralindia.cloudapp.azure.com
curl https://$DOMAIN/api/health
# {"status":"ok"}
```

**Get a test token**

```bash
curl -s -X POST https://$DOMAIN/api/eval/token \
  -H 'Content-Type: application/json' \
  -d '{"diet":"veg","allergens":["peanut"],"city":"Bengaluru","budget":500}'
# {"token":"tg_..."}
```

**MCP**

```bash
npx @modelcontextprotocol/inspector
```

In the page that opens:

1. Transport type: **Streamable HTTP**
2. URL: `https://<your-domain>/mcp`
3. Under Authentication, add the header `Authorization` with value `Bearer <token>`
4. Connect, then **List Tools**

**Incognito**

Open `https://<your-domain>` in a private window. You should see the padlock and the app, with no certificate warning. Also try it once on your phone over mobile data.

## 5. Running it

All commands run on the VM, inside `~/twiggy-genie`.

| Task | Command |
| --- | --- |
| Update to the latest code | `bash deploy/deploy.sh` |
| App logs | `docker compose -f docker-compose.prod.yml logs -f app` |
| Certificate and proxy logs | `docker compose -f docker-compose.prod.yml logs -f caddy` |
| Container status | `docker compose -f docker-compose.prod.yml ps` |
| Memory use | `free -h` and `docker stats --no-stream` |
| Restart the app | `docker compose -f docker-compose.prod.yml restart app` |
| Apply a changed `.env` | `docker compose -f docker-compose.prod.yml up -d` |

`docker compose logs` without `-f docker-compose.prod.yml` reads the local development file, so always pass it (or run `export COMPOSE_FILE=docker-compose.prod.yml` once per session).

Never run `down -v`. It deletes the database and the certificates.

### Backups

Run one by hand, then schedule it:

```bash
bash deploy/backup.sh
crontab -e
```

Add this line (runs every night at 02:30 UTC, keeps 7 days):

```
30 2 * * * bash /home/azureuser/twiggy-genie/deploy/backup.sh >> /home/azureuser/backups/backup.log 2>&1
```

To restore a backup:

```bash
docker compose -f docker-compose.prod.yml stop app
gunzip -c ~/backups/twiggy-YYYY-MM-DD-HHMM.sql.gz |
  docker compose -f docker-compose.prod.yml exec -T db \
  sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
docker compose -f docker-compose.prod.yml start app
```

These backups live on the same VM. Copy one to your laptop now and then with `scp`.

### Cost

Rough monthly figures in US dollars. Check the [pricing calculator](https://azure.microsoft.com/en-us/pricing/calculator/) for your region.

| Item | B1ms | B2s |
| --- | --- | --- |
| VM, running all month | 15 to 20 | 30 to 40 |
| 30 GB Standard SSD | about 3 | about 3 |
| Static public IP | about 4 | about 4 |

An unused Azure for Students credit of $100 covers either size until 31 January. Set a budget alert under **Cost Management** and check the remaining credit weekly. If the credit runs out, Azure disables the subscription and the site goes down.

### Keeping it up until 31 January

- Containers use `restart: unless-stopped` and Docker starts on boot, so the site comes back after a reboot or a crash. Test it once: `sudo reboot`, wait two minutes, call the health URL.
- A container that is only "unhealthy" (hung, not crashed) is not restarted automatically. Use a free uptime monitor on `/api/health` so you hear about it.
- Caddy renews the certificate by itself. Ports 80 and 443 must stay open.
- Do not stop or deallocate the VM, and keep auto-shutdown off.
- Security updates install automatically. If `/var/run/reboot-required` exists, reboot at a quiet time.
- Avoid deploying on the day of judging unless something is broken.

## 6. Troubleshooting

**No certificate / browser warning.** Read `logs caddy`. Then check:

- `nslookup <your-domain>` returns the VM's public IP.
- Ports 80 and 443 are open in the Azure network security group and in `sudo ufw status`.
- `DOMAIN` in `.env` has no `https://` and no typo.
- The log says `too many certificates` or `rateLimited`. Azure hostnames share one Let's Encrypt quota across all Azure users ([explained here](https://community.letsencrypt.org/t/hitting-rate-limit-for-swedencentral-cloudapp-azure-com/217855/24)). Set `ACME_EMAIL` so Caddy can use ZeroSSL, then run `bash deploy/deploy.sh`. If that fails too, use your own domain (or a free [DuckDNS](https://www.duckdns.org) name) pointing at the VM's IP, and put it in `DOMAIN`.

**502 Bad Gateway.** Caddy is up but the app is not answering. It takes up to a minute to start. If it stays, run `logs app`. The usual causes are a wrong database password or running out of memory.

**Password authentication failed.** You changed `POSTGRES_PASSWORD` after the database was created. Put the old one back, or change it inside Postgres with `ALTER USER`.

**Out of memory, or the build gets killed.** Check `free -h` shows 2 GB of swap. `dmesg | grep -i "out of memory"` tells you what was killed. Stop the app during the build (`docker compose -f docker-compose.prod.yml stop app`) and deploy again, or resize the VM to B2s.

**Disk full.** `df -h`, then `docker system prune -f`.

## Choices and trade-offs

**Why Caddy.** It gets and renews HTTPS certificates with no extra tool or cron job, and the whole config fits on one screen. Nginx would need certbot alongside it. One catch: `flush_interval -1` also means Caddy does not cancel the request to the app when a client disconnects early.

**Why Postgres in the same VM.** One machine, one bill, no network latency, and the data is small. The cost is that I own the backups, and if the VM dies the database goes with it. For a real product I would use Azure Database for PostgreSQL.

**Why not Kubernetes.** There is one app instance and one database. Kubernetes would add a control plane to learn and pay for, and solve nothing here. Compose restarts crashed containers, which is what this needs. The price is a few seconds of downtime on each deploy.

**Why build on the VM.** No registry or CI secrets to manage. The price is a slower deploy that uses the VM's memory. The next step would be for CI to push the image to a registry and the VM to pull it.
