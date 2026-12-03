#!/bin/bash
# io.tedd.cmphig -> io.tedd.cmp.hig (tracked files only, build/ .gradle/ 제외)
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
SELF=tools/rename_package.sh

git ls-files | grep -E '(^|/)io/tedd/cmphig(/|$)' | grep -vE '(^|/)(build|\.gradle)/' | sed -E 's#^(.*/)?io/tedd/cmphig(/.*)?$#\1io/tedd/cmphig#' | sort -u |
while read -r old; do
  new="${old%io/tedd/cmphig}io/tedd/cmp/hig"
  mkdir -p "$(dirname "$new")"
  git mv "$old" "$new"
done

git ls-files -z | grep -zvE '(^|/)(build|\.gradle)/' | grep -zv "^$SELF\$" |
  xargs -0 grep -lIE 'io\.tedd\.cmphig\b|io_tedd_cmphig|io/tedd/cmphig|"tedd", "cmphig"' 2>/dev/null |
  while read -r f; do
    perl -pi -e 's/\bio\.tedd\.cmphig\b/io.tedd.cmp.hig/g; s/Java_io_tedd_cmphig_/Java_io_tedd_cmp_hig_/g; s/\bio_tedd_cmphig_/io_tedd_cmp_hig_/g; s#\bio/tedd/cmphig\b#io/tedd/cmp/hig#g; s/"tedd", "cmphig"/"tedd", "cmp", "hig"/g' "$f"
  done
