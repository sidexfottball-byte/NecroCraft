# Drying Rack 3D resource bundles

The texture ZIPs contain the unchanged PNGs from the tested Drying Rack 3D
snapshot. Gradle copies each PNG, with its original path and bytes, into the
mod's resources during `processResources`. No code runs from these archives.

For art edits, unpack the relevant bundle, edit the original PNG and put it
back at the same path inside the ZIP. Leave the existing model IDs intact.
