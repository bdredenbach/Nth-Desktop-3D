"""Bake pebble relief, reflection normals and trail-edge depth in material space."""
from pathlib import Path

import numpy as np
from PIL import Image
from scipy.ndimage import distance_transform_edt, gaussian_filter

assets = Path(__file__).resolve().parents[1] / 'app/src/main/res/drawable-nodpi'
size = 768
shore = np.asarray(Image.open(assets / 'spatial_foreground.webp').resize((size, size)))
trail = np.asarray(Image.open(assets / 'spatial_trail.webp').resize((size, size)))
y, x = (np.indices((size, size)) + .5) / size
silhouette = shore[:, :, 3] > 127
distance = distance_transform_edt(silhouette) / size
light = gaussian_filter(shore[:, :, :3].mean(axis=2) / 255., 1.5)

# Locate the photographed boulders from the portrait reference framing. Convert
# every texel to that reference, including portions visible only in landscape.
px = 540 * ((x - .5) / (.54 * .84) + .5)
py = 1000 * (1 - (.94 - y) / .95)
ground = (py - 940) * .006 + .05 * np.sin(px / 87) - .029 * np.sin(px / 21)
boulders = [
    (142, 996, 89, 49, -.18, .88), (157, 938, 55, 26, .13, .64),
    (18, 929, 43, 25, .15, .61), (273, 935, 43, 22, -.29, .51),
    (380, 924, 51, 25, -.16, .52), (303, 951, 34, 17, -.12, .41),
    (360, 970, 35, 19, -.21, .37), (232, 997, 29, 15, -.24, .39),
    (81, 955, 26, 12, -.16, .34), (-10, 958, 63, 25, .05, .36),
    (267, 970, 13, 8, -.23, .20), (314, 980, 15, 8, -.40, .24),
    (235, 965, 9, 7, 0, .19),
]
for cx, cy, rx, ry, angle, rise in boulders:
    dx, dy = px - cx, py - cy
    u = (np.cos(angle) * dx + np.sin(angle) * dy) / rx
    v = (-np.sin(angle) * dx + np.cos(angle) * dy) / ry
    ground += np.maximum(0, 1 - u*u - v*v) ** .72 * rise

edge = np.interp(py, [750, 820, 860, 895, 931, 968, 1000], [650, 542, 490, 442, 408, 390, 369])
ground += np.clip((px-edge+3)/12, 0, 1) * 1.1
# Model the outer shoreline visible on wide displays from its own pebble relief.
outer = np.clip(np.maximum(-px, px-540) / 95, 0, 1)
ground = ground*(1-outer) + outer*(distance*6.8 - .26 + 2.2*(light-gaussian_filter(light, 12)))
ground += .7*(light-gaussian_filter(light, 6))
ground = np.where(silhouette, ground, -.5)
dy, dx = np.gradient(gaussian_filter(ground, 1) + light*.75)
bank = trail[:, :, 3] > 127
# Only the water-facing edge of the path can flood. Shrubs and high ground stay dry.
bank_height = distance_transform_edt(bank) / size / np.maximum(.12, y-.32)*12 - .23
bank_height += np.maximum(0, .49-y)*16
def encode(values):
    return np.uint8(np.clip(values, 0, 1)*255+.5)
# Reserve nonzero alpha so Android can retain the pebble channels everywhere.
out = np.stack((encode((ground+.8)/2.6), encode(.5+dx*5), encode(.5+dy*5),
                np.maximum(1, encode((bank_height+.8)/2.6))), axis=2)
Image.fromarray(out).save(assets/'spatial_relief.webp', lossless=True, method=6)
