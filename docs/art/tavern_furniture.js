// Compatibility entry point; models only. Recipes and blockstates are authoritative.
const {execFileSync} = require('child_process');
execFileSync(process.env.PYTHON || (process.platform === 'win32' ? 'python' : 'python3'), ['docs/art/mug.py'], {stdio:'inherit'});
