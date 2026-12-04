# Run-book: archive and drop the Irish directory data

**Spec**: [specs/006-retire-irish-directory/](../specs/006-retire-irish-directory/spec.md) (`#9015`, `#9016`, FR-010, SC-004) ·
**Decision**: [ADR-0020](adr/0020-retire-the-irish-directory.md)

The API stopped reading and writing `Gym`, `BjjEvent`, `Competition` and `Store`
in the release that retired the directory. The collections stay in each
environment's database until an operator archives them and, after a week with no
reads, drops them. Nothing in the API drops them.

The archive is kept indefinitely, readable only by the organiser and operators.
It holds gym contact details, so it is personal data: do not copy it anywhere
else.

## Before you start

- The archive container: a **private** container `directory-archive` in the
  environment's images storage account (`storage_images_account_name` in
  `bjjeire-terraform-azurerm-aks`, `storage_images_containers`). It does not
  exist yet: add it there, private (no public access), with read for the
  organiser and operators only. That repository is applied by its owner, never
  from this container.
- `mongodump`, `mongorestore` and `mongosh` (MongoDB Database Tools), and `az`
  signed in with write access to that container.
- The environment's MongoDB URI in `MONGODB_URI` (never paste it into a ticket
  or a log) and its database name in `MONGODB_DATABASE`.

## 1. Archive, before the release reaches the environment

FR-010 asks for the archive before the release removes the directory. Until
that release is deployed the old API may still write the four collections, and
`BjjEvent`'s TTL index keeps expiring documents, so the archive can fall behind
the live data. Step 4 catches that: the drop script compares the live counts
with this archive's and refuses on any difference. Archive again then. Run from a machine that can reach the environment's MongoDB (for AKS, a
`kubectl port-forward` to the `bjj-mongodb` service).

```bash
ENV=dev                       # dev | stg | prod
DATE=$(date -u +%Y-%m-%d)
OUT=directory-archive-$ENV-$DATE
for c in Gym BjjEvent Competition Store; do
  mongodump --uri "$MONGODB_URI" --db "$MONGODB_DATABASE" --collection "$c" --gzip --out "$OUT"
done
tar -czf "$OUT.tar.gz" "$OUT"
az storage blob upload --auth-mode login --account-name "<images account>" \
  --container-name directory-archive --name "$ENV/$DATE/$OUT.tar.gz" --file "$OUT.tar.gz"
```

## 2. Record the counts

Count the live documents at the moment of the dump and add a row to the table
below in the same pull request as the archive record (`#9015`, SC-004):

```bash
for c in Gym BjjEvent Competition Store; do
  echo "$c $(mongosh "$MONGODB_URI" --quiet --eval "db.getSiblingDB('$MONGODB_DATABASE').$c.countDocuments()")"
done
```

## 3. Prove the stored archive restores

Download the blob that was uploaded, not the local copy, restore it into a
scratch database and compare the counts with step 2. Do not restore into the
live database.

```bash
mkdir -p check && az storage blob download --auth-mode login --account-name "<images account>" \
  --container-name directory-archive --name "$ENV/$DATE/$OUT.tar.gz" --file "check/$OUT.tar.gz"
tar -xzf "check/$OUT.tar.gz" -C check
mongorestore --uri "$MONGODB_URI" --gzip --nsFrom "$MONGODB_DATABASE.*" --nsTo "directory_archive_check.*" "check/$OUT"
for c in Gym BjjEvent Competition Store; do
  echo "$c $(mongosh "$MONGODB_URI" --quiet --eval "db.getSiblingDB('directory_archive_check').$c.countDocuments()")"
done
mongosh "$MONGODB_URI" --quiet --eval "db.getSiblingDB('directory_archive_check').dropDatabase()"
```

Write "restored, counts match" (or what differed) in the table's last column.
A mismatch stops here: take the archive again.

## 4. Drop the live copies, a release later

Only after the release that removed the 410 routes (tasks.md T055) has run for a
week, and the API logs for that week show no request to `/api/v1/gym`,
`/api/v1/bjjevent`, `/api/v1/store` or `/api/v1/competition` and nothing reading
the four collections (`#9016`):

```bash
tools/directory-archive/drop-directory-collections.sh "$ENV" "$DATE"
```

The script refuses to run unless this file has a row for that environment and
date whose restore check says the counts match, and unless each collection's
live count still equals its archived count: a difference means something
changed after the dump (a late write, or `BjjEvent`'s TTL expiry), so archive
again. It then asks for confirmation.

## Archive record

| Environment | Date (UTC) | Gym | BjjEvent | Competition | Store | Archive path | Restore check |
|---|---|---|---|---|---|---|---|
