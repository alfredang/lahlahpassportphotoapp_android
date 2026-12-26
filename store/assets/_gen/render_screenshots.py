#!/usr/bin/env python3
"""Frame raw emulator captures as Play screenshots in the LahLah family style.

  python3 store/assets/_gen/render_screenshots.py <folder with the store-*.png captures>

The inputs are raw 1080x2400 captures from the StoreScreenshots instrumentation test, which uses a
drawn portrait, never a real person's photo.
Needs Pillow and Playwright (Chromium).
"""
import base64, io, os, sys
from PIL import Image
from playwright.sync_api import sync_playwright

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "screenshots")
# source, output, title, subtitle, bottom of the capture to keep (2400 = whole screen)
SHOTS = [("home", "1_home", "Right the first time", "Take a selfie or pick a photo", 2400),
         ("photos", "2_photos", "All your photos", "Open, edit and print them again", 2400),
         ("crop", "3_crop", "Crop it your way", "Move, zoom and straighten", 2400),
         ("filters", "4_filters", "Filters and background", "With a warning where edits are not accepted", 2400),
         ("sheet", "5_print", "Print at home", "Up to six photos on one 4×6 sheet", 1555),
         ("countries", "6_countries", "Ten country sizes", "Singapore, US, UK, Schengen and more", 2400),
         ("settings", "7_settings", "Private by design", "Your photos never leave your phone", 2400)]
FONT = "font-family:-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif"

with sync_playwright() as p:
    browser = p.chromium.launch()
    for source, name, title, sub, bottom in SHOTS:
        raw = Image.open(os.path.join(sys.argv[1], "store-" + source + ".png")).convert("RGB").crop((0, 80, 1080, bottom))
        buffer = io.BytesIO(); raw.save(buffer, "PNG")
        uri = "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode()
        # A cropped capture runs off the bottom edge of the picture.
        frame = ("width:690px;border-radius:56px;border:14px solid #1C1B19;margin-top:64px" if bottom == 2400 else
                 "width:940px;border-radius:64px 64px 0 0;border:16px solid #1C1B19;border-bottom:0;position:absolute;bottom:0;left:70px")
        page = browser.new_page(viewport={"width": 1080, "height": 1920})
        page.set_content(f"""<style>*{{margin:0;box-sizing:border-box;{FONT}}}</style>
          <div style="position:relative;width:1080px;height:1920px;overflow:hidden;background:linear-gradient(135deg,#FBF9F4,#ECE9E0);text-align:center;padding-top:104px">
          <div style="font-size:78px;font-weight:800;letter-spacing:-2px;color:#1C1B19">{title}</div>
          <div style="font-size:39px;font-weight:600;margin-top:16px;color:#B24A18">{sub}</div>
          <img src="{uri}" style="{frame};box-shadow:0 30px 70px rgba(0,0,0,.22)"></div>""")
        page.wait_for_timeout(500)
        path = os.path.join(OUT, name + ".png")
        page.screenshot(path=path); page.close()
        Image.open(path).convert("RGB").save(path); print(path)
    browser.close()
