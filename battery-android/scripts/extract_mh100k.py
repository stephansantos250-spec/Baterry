#!/usr/bin/env python3
"""Reproduce the credited MH-100K subset from the pinned source CSV; no APKs needed."""
import csv, re, sys
if len(sys.argv) != 2:
    raise SystemExit('Usage: python3 scripts/extract_mh100k.py mh100_labels.csv')
hashes = set()
with open(sys.argv[1], encoding='utf-8', newline='') as f:
    for row in csv.DictReader(f):
        if int(row['CLASS']) == 1 and all(int(row[k]) >= 10 for k in ('vt_detection', 'VT_Malware_Deteccao', 'AZ_Malware_Deteccao')):
            value = row['SHA256'].lower()
            if not re.fullmatch(r'[0-9a-f]{64}', value):
                raise ValueError('Invalid SHA-256')
            hashes.add(value)
print('# Subconjunto MH-100K, CC BY 4.0. Ver MH100K-ATTRIBUTION.txt.')
print('\n'.join(sorted(hashes)))
