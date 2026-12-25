# Deploy to a VPS

A push to `main` runs the tests, builds the images, pushes them to `ghcr.io` and starts them on
the server over SSH (job `deploy` in `.github/workflows/ci.yml`). The server never builds.

Nginx serves the frontend and passes `/api` to the backend. It is the only service with public
ports (80 and 443).

## First setup

Do this once, **before** the first push to `main`. The server needs Docker, open ports 80 and 443,
and a DNS `A` record of the domain that points to it.

### 1. Deploy user (on the server, as root)

```bash
adduser --disabled-password --gecos "" deploy
usermod -aG docker deploy
install -d -o deploy -g deploy -m 750 /opt/retailhub
install -d -o deploy -g deploy -m 700 /home/deploy/.ssh
```

Membership of the `docker` group equals root access, so protect the key of this user.

### 2. SSH key for GitHub Actions (on your computer)

```bash
ssh-keygen -t ed25519 -N "" -C github-actions -f ~/.ssh/retailhub_deploy
cat ~/.ssh/retailhub_deploy.pub
```

Put the printed line in `/home/deploy/.ssh/authorized_keys` on the server, then as root:

```bash
chown deploy:deploy /home/deploy/.ssh/authorized_keys
chmod 600 /home/deploy/.ssh/authorized_keys
```

### 3. Configuration and JWT keys

Copy the files from your computer:

```bash
scp -i ~/.ssh/retailhub_deploy deploy/compose.yml deploy@SERVER_IP:/opt/retailhub/
scp -i ~/.ssh/retailhub_deploy deploy/.env.example deploy@SERVER_IP:/opt/retailhub/.env
```

On the server, as root. Fill in every value of `.env`; `openssl rand -hex 24` makes a good
`DB_PASSWORD`. The password is only read when the database is created, so choose it now.

```bash
cd /opt/retailhub
nano .env
chown deploy:deploy .env && chmod 600 .env

mkdir -p keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out keys/privateKey.pem
openssl pkey -in keys/privateKey.pem -pubout -out keys/publicKey.pem
# 185 is the user of the backend container
chown -R 185 keys && chmod 500 keys && chmod 400 keys/*.pem
```

### 4. First HTTPS certificate (on the server)

Nginx cannot start without a certificate. Replace the domain and the email address:

```bash
cd /opt/retailhub
docker compose run --rm -p 80:80 --entrypoint certbot certbot certonly --standalone \
  -d retailhub.example.com -m you@example.com --agree-tos --no-eff-email
```

The `certbot` service renews it from then on.

### 5. GitHub secrets

Repository > Settings > Secrets and variables > Actions:

| Secret | Value |
|---|---|
| `VPS_HOST` | IP address of the server |
| `VPS_SSH_KEY` | content of `~/.ssh/retailhub_deploy` (the private key) |
| `VPS_KNOWN_HOSTS` | output of `ssh-keyscan -t ed25519 SERVER_IP` |

### 6. Daily backup (on the server)

Add this line with `crontab -u deploy -e`:

```
0 2 * * * bash /opt/retailhub/backup.sh > /dev/null
```

Backups stay on the server for 7 days. Copy them to another place too, or they are lost together
with the server:

```bash
scp -i ~/.ssh/retailhub_deploy "deploy@SERVER_IP:/opt/retailhub/backups/*.gz" .
```

### 7. Super admin

Production has no default accounts. Register an account on the website, verify it, then run this on
the server with your email address:

```bash
cd /opt/retailhub
docker compose exec -T postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"' <<'SQL'
UPDATE user_roles SET role_id = (SELECT id FROM roles WHERE name = 'SUPER_ADMIN')
WHERE user_id = (SELECT id FROM users WHERE email = 'you@example.com');
SQL
```

It must print `UPDATE 1`. Log in again to get the new role.

## Daily use (on the server, in `/opt/retailhub`)

| Task | Command |
|---|---|
| Status | `docker compose ps` |
| Backend log | `docker compose logs -f --tail 100 backend` |
| Restart after a change in `.env` | `docker compose up -d` |
| Backup now | `bash backup.sh` |
| Roll back | `bash deploy.sh <older commit sha>` |

If a new version does not start, the deploy goes back to the version before it and the job fails.
A wrong value in `.env` breaks the older version too, so correct that by hand.

A rollback does not undo migrations. It works for versions of the last 7 days, whose images are
still on the server.

### Restore a backup

This replaces the current data:

```bash
bash backup.sh
docker compose stop backend
docker compose exec -T postgres sh -c 'dropdb -U "$POSTGRES_USER" "$POSTGRES_DB" && createdb -U "$POSTGRES_USER" "$POSTGRES_DB"'
gunzip -c backups/FILE.sql.gz | docker compose exec -T postgres sh -c 'psql -q -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
docker compose start backend
```
