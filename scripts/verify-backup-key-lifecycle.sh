#!/usr/bin/env bash
# Exercise backup key custody, rotation and recovery with disposable OpenPGP keys.
set -euo pipefail
umask 077

work=$(mktemp -d /tmp/financecli-key-lifecycle.XXXXXXXX)
cleanup() {
    for keyring in old new recovery empty; do
        gpgconf --homedir "$work/$keyring" --kill gpg-agent >/dev/null 2>&1 || true
    done
    rm -rf -- "$work"
}
trap cleanup EXIT

mkdir "$work"/{old,new,recovery,empty,escrow}
passphrase="$work/fixture-passphrase"
gpg --no-options --homedir "$work/empty" --gen-random 2 32 | base64 > "$passphrase"

gpg_at() {
    local keyring=$1
    shift
    gpg --no-options --homedir "$work/$keyring" --batch --no-tty --no-auto-key-retrieve "$@"
}

private_gpg() {
    local keyring=$1
    shift
    gpg_at "$keyring" --pinentry-mode loopback --passphrase-file "$passphrase" "$@"
}

decrypt() {
    private_gpg "$1" --decrypt "$2" 2>/dev/null
}

reject_decryption() {
    if decrypt "$1" "$2" >/dev/null; then
        printf 'Unexpected access through the %s fixture keyring\n' "$1" >&2
        exit 1
    fi
}

old_recipient='FinanceCLI Old Fixture <old@example.invalid>'
new_recipient='FinanceCLI New Fixture <new@example.invalid>'
private_gpg old --quick-generate-key "$old_recipient" default default 1d 2>/dev/null
private_gpg new --quick-generate-key "$new_recipient" default default 1d 2>/dev/null

printf 'account,currency,amount\nold-fixture,EUR,12.34\n' > "$work/old.csv"
printf 'account,currency,amount\nnew-fixture,XOF,1250\n' > "$work/new.csv"

gpg_at old --trust-model always --recipient "$old_recipient" --output "$work/old.gpg" --encrypt "$work/old.csv"
gpg_at new --trust-model always --recipient "$new_recipient" --output "$work/new.gpg" --encrypt "$work/new.csv"
private_gpg old --output "$work/escrow/recovery-key.gpg" --export-secret-keys "$old_recipient" 2>/dev/null

for path in "$work"/{old,new,recovery,empty,escrow}; do
    test "$(stat -c '%a' "$path")" = 700
done
test "$(stat -c '%a' "$passphrase")" = 600
test "$(stat -c '%a' "$work/escrow/recovery-key.gpg")" = 600
for keyring in old new; do
    key_files="$work/$keyring/private-keys-v1.d"
    test "$(stat -c '%a' "$key_files")" = 700
    test -n "$(find "$key_files" -maxdepth 1 -type f -print -quit)"
    test -z "$(find "$key_files" -maxdepth 1 -type f -perm /077 -print -quit)"
done
printf 'Private directory and key file permissions verified.\n'

decrypt old "$work/old.gpg" | cmp - "$work/old.csv"
decrypt new "$work/new.gpg" | cmp - "$work/new.csv"
reject_decryption new "$work/old.gpg"
reject_decryption old "$work/new.gpg"
printf 'Rotation verified: old and new archives remain available to their respective keys.\n'

reject_decryption empty "$work/old.gpg"
reject_decryption recovery "$work/old.gpg"
private_gpg recovery --import "$work/escrow/recovery-key.gpg" >/dev/null 2>&1
gpgconf --homedir "$work/recovery" --kill gpg-agent
printf 'incorrect fixture passphrase\n' > "$work/wrong-passphrase"
if gpg_at recovery --pinentry-mode loopback --passphrase-file "$work/wrong-passphrase" \
    --decrypt "$work/old.gpg" >/dev/null 2>&1; then
    printf 'Recovery identity accepted an incorrect passphrase\n' >&2
    exit 1
fi
decrypt recovery "$work/old.gpg" | cmp - "$work/old.csv"
printf 'Recovery verified: a separate keyring restored the exact synthetic file from escrow.\n'

decrypt old "$work/old.gpg" | gpg_at new --trust-model always --recipient "$new_recipient" \
    --output "$work/rotated.gpg" --encrypt
decrypt new "$work/rotated.gpg" | cmp - "$work/old.csv"
reject_decryption old "$work/rotated.gpg"
decrypt recovery "$work/old.gpg" | cmp - "$work/old.csv"
printf 'Re-encryption verified: the original stays recoverable and the new copy opens only with the new key.\n'
