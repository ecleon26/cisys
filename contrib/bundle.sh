#!/bin/sh
# Packs the native binary (make native) and the frontend (make build) into
# target/cisys-<version>-linux-<arch>.tar.gz, laid out as installed in /opt/cisys.
set -eu
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$root"

set -- target/cisys-*-runner
if [ "$#" -ne 1 ] || [ ! -f "$1" ]; then
  echo "bundle: build the native binary first (make native)" >&2
  exit 1
fi
if [ ! -f src/frontend/dist/index.html ]; then
  echo "bundle: build the frontend first (make build)" >&2
  exit 1
fi
version=${1#target/cisys-}
version=${version%-runner}
name=cisys-$version-linux-$(uname -m)
out=target/$name

rm -rf "$out" "$out.tar.gz"
mkdir -p "$out/bin" "$out/contrib/keycloak/themes"
cp "$1" "$out/bin/cisys"
# JDK libraries for the report charts (AWT), loaded from beside the binary.
for lib in target/*.so; do
  [ -f "$lib" ] && cp "$lib" "$out/bin/"
done
cat > "$out/bin/cisys-admin" <<'EOF'
#!/bin/sh
exec "$(dirname "$0")/cisys" admin "$@"
EOF
chmod 755 "$out/bin/cisys" "$out/bin/cisys-admin"
cp -r deploy "$out/deploy"
rm -rf "$out/deploy/frontend" "$out/deploy/.env"
cp -r src/frontend/dist "$out/deploy/frontend"
cp -r contrib/keycloak/themes/cisys "$out/contrib/keycloak/themes/cisys"
cp LICENSE README.md "$out/"

tar -C target -czf "$out.tar.gz" "$name"
echo "$out.tar.gz"
