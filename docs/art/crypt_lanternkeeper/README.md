# Фонарщик Склепов: исходники модели

- `model.py` — кубы, кости, текстура и ключевые кадры анимаций (idle, float, attack, soul_harvest).
- `build_bbmodel.py <папка>` — пишет `crypt_lanternkeeper.bbmodel` (Modded Entity, box UV, 64×64) и `crypt_lanternkeeper.png`.
- `gen_java.py <папка>` — пишет `ModelCryptLanternkeeper.java` с теми же анимациями (Catmull-Rom, как в Blockbench).
- `render.py <папка>` — софтверное превью кадров (numpy, Pillow), без Blockbench.

Готовые файлы: `models/blockbench/crypt_lanternkeeper.bbmodel`, `client/ModelCryptLanternkeeper.java`, `textures/entity/crypt_lanternkeeper*.png`.
