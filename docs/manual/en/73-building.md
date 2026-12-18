\newpage

# Building

## Development workflow

[**cisys**][cisys] uses [Quarkus][quarkus] for the backend and a [Vite][vite] dev server for the React frontend. They are started separately.

It needs Java 25 or later, Maven, Node.js 24 and npm, and Docker Compose or Podman with Compose. Building the manual also needs Pandoc with the Eisvogel template.

In development the services listen on

* `http://localhost:6173` - the frontend (Vite)
* `http://localhost:9080` - the backend API, with a Java debugger on port 6005
* `http://localhost:9180` - Keycloak
* `127.0.0.1:6432` - PostgreSQL, database, user and password `cisys`

Start the support services from the repository root

```sh
make platform-start
```

create the master key once, after the first build, for team tokens and webhooks

```sh
mvn -q compile
contrib/cisys-admin master-key -g
```

then the application stack

```sh
make run
```

To stop the application press Ctrl+c in the application window, and

```sh
make platform-stop
```

Use

```sh
make clean
```

when you need to clear `target/` and force a fresh rebuild.

## Tests and checks

```sh
make test
```

The backend tests run against a PostgreSQL container started by Quarkus Dev Services, so Docker or Podman must be running; they do not need Keycloak or the `make platform-start` database. cisys supports PostgreSQL only. `make test` runs the frontend lint (`npm run lint`), the formatting check, Checkstyle and then the backend tests. The frontend Vitest tests run with `npm --prefix src/frontend run test`, or as part of `make check`. The Husky `pre-commit` hook runs ESLint on staged frontend files; there is no `pre-push` hook. Bypass the hook once with `--no-verify`.

## Production build

```sh
make package
```

This builds the backend into `target/quarkus-app` and the frontend into `src/frontend/dist`. Build from a Git checkout: the version and commit shown to admins in the footer come from it.

```sh
make bundle
```

This builds the native binary with [Mandrel][mandrel] in a container, so Podman or Docker must be running, and packs it with the frontend and `deploy/` into `target/cisys-<version>-linux-<arch>.tar.gz`. The **Installing** chapter covers installing it.

## Releases

Pushing a tag `<version>`, such as `0.2.0`, that matches the version in `pom.xml` runs `.github/workflows/release.yml`. It builds the bundle on `x86_64` and `aarch64` and publishes both with `SHA256SUMS` as a GitHub release. Run by hand from the **Actions** tab, it builds the bundles as workflow artifacts only.

## PostgreSQL upgrades

The development database runs PostgreSQL 19. The image keeps each major version's data in its own directory of the `cisys-postgres` volume, and PostgreSQL 19 does not start while the volume still holds PostgreSQL 18 data. Either start fresh with `make reset`, which deletes the local data, or dump the database with a temporary PostgreSQL 18 container and restore it into PostgreSQL 19 before starting cisys; `docs/BUILDING.md` lists the commands.

## Makefile

The targets are

* `all` - Clean, lint and run (Default)
* `setup` - Install frontend dependencies and the Git hooks
* `clean` - Clean
* `lint` - Run the frontend ESLint check
* `check` - Run the frontend checks (lint, Vitest tests and build), as CI does
* `format` - Format the backend (OpenRewrite and google-java-format) and the frontend (Prettier)
* `format-check` - Check the formatting without changing anything, as CI does
* `checkstyle` - Run the Checkstyle rules in `checkstyle.xml`
* `build` - Build the frontend
* `package` - Build the frontend and the backend for an install
* `native` - Build the native binary
* `bundle` - Build the frontend and the native binary and pack them for an install
* `build-info` - Write the version and commit that admins see in the footer to `target/classes/git.properties`; every Maven build does this too
* `run` - Run the backend and the frontend in development mode, after `build-info`
* `test` - Run the frontend lint, the formatting check, Checkstyle and the backend test cases
* `docs` - Generate the manual
* `platform-start` - Start compose services (PostgreSQL + Keycloak)
* `platform-stop` - Stop the compose services
* `reset` - Stop the compose services and delete their data volumes, after confirmation
* `full` - Run everything (platform-start, clean, frontend, lint, test, build, docs, run)

## Manual

The manual is built with [Pandoc][pandoc] and the Eisvogel template:

```sh
cd docs/manual/en
./generate-manual.sh
```

This creates `target/cisys-en.html` and `target/cisys-en.pdf`.
