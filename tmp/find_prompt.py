import os
import re

print("Starting memory scan of process 6 (control-plane-api)...")

pid = 6
maps_path = f"/proc/{pid}/maps"
mem_path = f"/proc/{pid}/mem"

if not os.path.exists(maps_path) or not os.path.exists(mem_path):
    print("Process maps or mem not found.")
    exit(1)

# Find all blocks of ZIP files in memory
# A ZIP file starts with PK\x03\x04 and can be up to several megabytes.
# Let's locate regions with 'rw-p' permissions
regions = []
with open(maps_path, 'r') as f:
    for line in f:
        parts = line.split()
        if len(parts) >= 2:
            addr, perms = parts[0], parts[1]
            if 'r' in perms and 'w' in perms and 'p' in perms:  # rw-p
                start_hex, end_hex = addr.split('-')
                regions.append((int(start_hex, 16), int(end_hex, 16)))

print(f"Found {len(regions)} rw-p memory regions to scan.")

# Open mem file
try:
    mem_file = open(mem_path, 'rb')
except Exception as e:
    print(f"Failed to open mem: {e}")
    exit(1)

zip_blocks = []
total_scanned = 0

for start, end in regions:
    size = end - start
    if size <= 0 or size > 100 * 1024 * 1024: # skip huge regions
        continue
    try:
        mem_file.seek(start)
        data = mem_file.read(size)
        total_scanned += len(data)
        
        # Search for PK\x03\x04
        idx = 0
        while True:
            idx = data.find(b"PK\x03\x04", idx)
            if idx == -1:
                break
            
            # Found a potential ZIP start! Let's extract some bytes or try to find where it ends
            # Usually a zip ends with PK\x05\x06 followed by 18 bytes of end-of-central-directory
            # Let's find PK\x05\x06 after idx
            eocd_idx = data.find(b"PK\x05\x06", idx)
            if eocd_idx != -1:
                zip_len = eocd_idx - idx + 22 # standard EOCD is at least 22 bytes
                # read comment length
                if eocd_idx + 21 < len(data):
                    comment_len = int.from_bytes(data[eocd_idx+20:eocd_idx+22], 'little')
                    zip_len += comment_len
                
                zip_data = data[idx : idx + zip_len]
                # Validate if it looks like a real zip of reasonable size (e.g. > 1000 bytes)
                if zip_len > 100:
                    print(f"Found ZIP block in memory! Start={start+idx}, Len={zip_len}")
                    zip_blocks.append(zip_data)
            
            idx += 4
    except Exception as e:
        pass

mem_file.close()

print(f"Scan completed. Total scanned memory: {total_scanned / 1024 / 1024:.2f} MB")
print(f"Found {len(zip_blocks)} distinct ZIP files in memory.")

# Deduplicate identical zip blocks
unique_zips = []
for zb in zip_blocks:
    if zb not in unique_zips:
        unique_zips.append(zb)

print(f"Found {len(unique_zips)} unique ZIP files.")

for i, zb in enumerate(unique_zips):
    out_path = f"extracted_file_{i+1}.zip"
    with open(out_path, "wb") as out_f:
        out_path_abs = os.path.abspath(out_path)
        out_f.write(zb)
    print(f"Saved extracted ZIP {i+1} to {out_path_abs} ({len(zb)} bytes)")
