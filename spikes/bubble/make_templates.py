"""Renders digit templates from Roboto. usage: make_templates.py Roboto-Regular.ttf out.txt"""
import sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont
W, H = 12, 18
out = []
for weight in (400, 500, 700):
    f = ImageFont.truetype(sys.argv[1], 144)
    f.set_variation_by_axes([weight, 100, 0])
    for c in '0123456789mk':
        im = Image.new('L', (400, 300))
        ImageDraw.Draw(im).text((60, 40), c, font=f, fill=255)
        im = im.crop(im.getbbox())
        g = np.array(im.resize((W, H), Image.BOX)).flatten()
        out.append(f"{c} {im.width / im.height:.4f} " + ''.join(f"{v:02x}" for v in g))
open(sys.argv[2], 'w', newline='\n').write('\n'.join(out) + '\n')
