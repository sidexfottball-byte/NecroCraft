// Takes the animations out of the knights' .bbmodel files (as saved by Blockbench) into the game's resources.
const fs = require('fs'), path = require('path');
const from = path.join(__dirname, '..', '..', 'models', 'blockbench');
const to = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft', 'models', 'entity');

for (const name of ['shadow_igris', 'shadow_bellion']) {
  const model = JSON.parse(fs.readFileSync(path.join(from, name + '.bbmodel'), 'utf8'));
  const clips = {};
  for (const animation of model.animations) {
    const bones = {};
    for (const animator of Object.values(animation.animators)) {
      const bone = {};
      for (const frame of animator.keyframes) {
        const point = frame.data_points[0];
        (bone[frame.channel] = bone[frame.channel] || []).push([frame.time, +point.x || 0, +point.y || 0, +point.z || 0]);
      }
      for (const track of Object.values(bone)) track.sort((a, b) => a[0] - b[0]);
      bones[animator.name] = bone;
    }
    clips[animation.name] = { length: animation.length, loop: animation.loop === 'loop', bones };
  }
  fs.writeFileSync(path.join(to, name + '_anim.json'), JSON.stringify(clips));
  console.log(name, Object.keys(clips).length, 'clips');
}
