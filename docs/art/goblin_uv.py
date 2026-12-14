def constrain_uv(elements):
    # Forge 1.12's implicit UV projects block positions directly into the atlas.
    # Links deliberately overlap adjacent blocks, but must sample their own sprite.
    for el in elements:
        a, b = el['from'], el['to']
        for side, face in el['faces'].items():
            axes = (0, 2) if side in ('up','down') else (2, 1) if side in ('east','west') else (0, 1)
            if 'uv' in face or all(0 <= a[i] <= b[i] <= 16 for i in axes):
                continue
            u, v = [min(15, b[i] - a[i])/2 for i in axes]
            face['uv'] = [round(x,4) for x in (8-u, 8-v, 8+u, 8+v)]
