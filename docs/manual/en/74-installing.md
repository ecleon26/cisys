\newpage

# Installing

This is the supported way to run [**cisys**][cisys] on one Linux host, from a release bundle unpacked in `/opt/cisys`.

* The backend runs on the host as a systemd user service of a dedicated `cisys` user, with rootless Podman for the builds.
* PostgreSQL, [Keycloak][keycloak] in production mode and Caddy run from `deploy/compose.yaml`, as root.
* Caddy terminates TLS and serves everything on one origin: the frontend at `/`, the backend at `/api` and Keycloak at `/auth`.

The builds still run repository code on this host, so only build trusted repositories. See the **Security** chapter.

## Requirements

* A Linux host on `x86_64` or `aarch64` with systemd, Podman, `podman-compose` and `fontconfig`, which the charts in the PDF reports need
* A DNS name for the host, with ports 80 and 443 reachable for the certificate

## Install

Download `cisys-<version>-linux-<arch>.tar.gz` for the host's architecture (`uname -m`) and `SHA256SUMS` from the [releases][releases], then:

```sh
sha256sum --ignore-missing -c SHA256SUMS
sudo mkdir -p /opt/cisys
sudo tar -xzf cisys-<version>-linux-$(uname -m).tar.gz -C /opt/cisys --strip-components=1
cd /opt/cisys
```

The bundle holds the native binary `bin/cisys`, `bin/cisys-admin`, the frontend in `deploy/frontend` and the rest of `deploy/`. The commands below run in `/opt/cisys`.

To build the bundle from a Git checkout instead, with JDK 25, Maven, Node.js 24 and Podman or Docker, run `make bundle` and unpack `target/cisys-<version>-linux-<arch>.tar.gz` the same way. The **Building** chapter has the details.

## The cisys user

```sh
sudo useradd --system --create-home cisys
sudo loginctl enable-linger cisys
```

Lingering keeps the user's systemd manager running, which the service and the build cgroups need. The user needs subordinate ids for rootless Podman; check `/etc/subuid` and `/etc/subgid`.

Create the master key as that user:

```sh
sudo -iu cisys /opt/cisys/bin/cisys-admin master-key -g
```

## Configuration

```sh
sudo cp deploy/.env.example deploy/.env
sudo chmod 600 deploy/.env
sudo install -d /etc/cisys
sudo install -m 640 -g cisys deploy/cisys.env.example /etc/cisys/cisys.env
```

Fill in `deploy/.env` with `sudoedit`, creating each secret with `openssl rand -base64 32`. In `/etc/cisys/cisys.env`, use the same `DB_PASSWORD` and `KEYCLOAK_ADMIN_CLIENT_SECRET`, and replace `ci.example.com` with `CISYS_DOMAIN`. Two settings there must match Caddy:

* `QUARKUS_HTTP_PORT` is `8080`, the port the `Caddyfile` proxies `/api` to. Change both together.
* `QUARKUS_HTTP_HOST_VALIDATION_ALLOWED_HOSTS` is the domain. Caddy passes the browser's `Host` header on, and the backend answers `400` to any other host.

## Start

```sh
sudo deploy/up.sh
```

`up.sh` exits with an error naming each service that is not running. `compose.yaml` sets `CISYS_API_URL` to `https://<domain>` for Keycloak, so the sign-in pages load the branding through Caddy.

Keycloak imports the realm on the first start only. Change the realm later in the Keycloak admin console at `https://<domain>/auth/admin`, with the `KC_BOOTSTRAP_ADMIN_*` account. Caddy answers `403` there unless the request comes from a private network, such as the LAN or a VPN; change the `@admin` matcher in the `Caddyfile` to allow other addresses.

Then install and start the backend:

```sh
sudo -u cisys mkdir -p ~cisys/.config/systemd/user
sudo install -o cisys -g cisys deploy/cisys.service ~cisys/.config/systemd/user/cisys.service
sudo systemctl --user -M cisys@ daemon-reload
sudo systemctl --user -M cisys@ enable --now cisys
curl -fsS --retry 10 --retry-delay 3 -o /dev/null -w '%{http_code}\n' https://<domain>/api/stats/public
sudo journalctl _SYSTEMD_USER_UNIT=cisys.service -f
```

The `curl` checks that Caddy reaches the backend; it prints `200`.

Open `https://<domain>`, sign in as `admin` with `CISYS_ADMIN_PASSWORD` and choose a new password. Add more users from the **Users** page.

## Upgrade

1. Back up the databases (see below).
2. Download and check the new bundle (see **Install**).
3. Run `sudo systemctl --user -M cisys@ stop cisys`.
4. Run `sudo rm -rf /opt/cisys/bin /opt/cisys/deploy/frontend` and unpack the new bundle as under **Install**. This replaces the files in `deploy/` except `.env`, so keep a copy of any you changed, such as the `Caddyfile`.
5. Install the unit again, as it may have changed:

   ```sh
   sudo install -o cisys -g cisys deploy/cisys.service ~cisys/.config/systemd/user/cisys.service
   sudo systemctl --user -M cisys@ daemon-reload
   ```

6. Run `cd deploy && sudo podman-compose restart caddy`. Caddy keeps serving the directory it mounted at start, which the unpack replaced.
7. Run `sudo systemctl --user -M cisys@ start cisys`. Flyway migrates the database at startup.

### From 0.1.0

0.1.0 was installed from a Git checkout, such as `/opt/cisys/src`, with the backend in `/opt/cisys/quarkus-app`. Move it to the bundle once:

1. Back up the databases (see below), from the checkout's `deploy/`.
2. Stop the backend and the services, keeping their data:

   ```sh
   sudo systemctl --user -M cisys@ stop cisys
   cd /opt/cisys/src/deploy && sudo podman-compose down
   ```

3. Unpack the bundle as under **Install**.
4. Copy the settings over, and any change you made to the `Caddyfile`:

   ```sh
   sudo install -m 600 /opt/cisys/src/deploy/.env /opt/cisys/deploy/.env
   ```

5. Run `sudo rm -rf /opt/cisys/quarkus-app`.
6. Run `sudo deploy/up.sh`, then install the unit and start the backend as under **Start**.

Both `deploy/` folders give the same compose project name, so PostgreSQL and Keycloak keep their data. `/etc/cisys/cisys.env` and the master key stay where they are. Remove the checkout once cisys runs.

A new PostgreSQL major version (the compose file uses PostgreSQL 19) does not start on the data of the previous one. Dump both databases with the old image first (see **Backup**), remove the old data from the `postgres` volume, start the new image, and restore both dumps with `pg_restore` before starting cisys.

## Backup

```sh
cd deploy
sudo podman-compose exec -T postgres pg_dump -U cisys -Fc cisys > cisys.dump
sudo podman-compose exec -T postgres pg_dump -U cisys -Fc keycloak > keycloak.dump
```

Build logs and artifacts are stored in the `cisys` database. Also keep `~cisys/.cisys/master.key`, `deploy/.env` and `/etc/cisys/cisys.env`.

## Hardening

* The API (port `8080`) and the management interface (`/health`, `/metrics` on port `9000`) listen on `127.0.0.1` only.
* The Keycloak admin console at `/auth/admin` is reachable from private networks only; see **Start**.
* Builds cannot reach the host's own addresses through the egress proxy. If the public address of the domain is not on the host itself, for example behind NAT, do not allow the domain under **Settings > Network**.
