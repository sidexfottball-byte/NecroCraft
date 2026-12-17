# Packed spider meshes (NCPM1)

These ten generated files are game payloads, not editable sources. Their classic
counterparts in `src/main/resources` and the authoring assets remain in the
project. Gradle validates the manifest and copies the generated files over the
same runtime paths. A normal Gradle build uses the checked-in bytes and does
not need Python.

To regenerate after changing one of the ten source meshes, run
`python3 docs/tools/pack_lossless_meshes.py` from the repository. For a read-only
check use `python3 docs/tools/pack_lossless_meshes.py --check`. The packer and
independent inverse use the Python standard library (3.9+). The manifest
records the SHA-256 of both gzip payloads and the exact decompressed legacy
data. Regenerating with a different zlib release may change the deflate
wrapper, not the decoded mesh. The release includes the checked-in wrapper.

The gzip stream begins with `NCPM`, a version byte (1), a zero reserved byte,
and big-endian shape data, original framing bytes, and lane indices. Each
group shares the exact duplicate float-bit lanes across its frames. Its
payload contains the four byte planes of 32-bit modular, per-lane differences,
starting with an absolute first row. The original framing is retained
verbatim. No float rounding or quantization is performed. The Java reader
checks the compact stream's bounds, tables, lengths and gzip trailer before
emitting the original data. It expands one row at a time.

Classic gzip resources are still read directly. Resource lookup uses the
original paths and Minecraft's normal priority, including overriding one of
these files with a classic gzip resource pack. The format does not change
Minecraft registry names, geometry, animations, textures, or saves.
