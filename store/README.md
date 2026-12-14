# Google Play graphics

Everything here is drawn by the app's own code (`app/src/test/.../overlay/StoreGraphicsTest.kt`),
so there is nothing to license. CI renders a fresh set on every push to master and uploads it as
the artifact **play-store-graphics**; the copies in `play/` are the reviewed set from spec 006.

| File | Play Console slot | Size and format | Play's rule |
| --- | --- | --- | --- |
| `play/icon-512.png` | App icon | 512 x 512, 32-bit PNG with alpha | 512 x 512, PNG, up to 1 MB |
| `play/feature-graphic-en.jpg` | Feature graphic (English listing) | 1024 x 500 JPEG | exactly 1024 x 500, JPEG or 24-bit PNG, no alpha |
| `play/feature-graphic-vi.jpg` | Feature graphic (Vietnamese listing) | 1024 x 500 JPEG | same |
| `play/phone-en-1.jpg` ... `phone-en-5.jpg` | Phone screenshots (English) | 1080 x 1920 JPEG | 2 to 8 images, 320 to 3840 px per side, long side at most twice the short side; 9:16 portrait |
| `play/phone-vi-1.jpg` ... `phone-vi-5.jpg` | Phone screenshots (Vietnamese) | 1080 x 1920 JPEG | same |

The five screenshots, in order:

1. Smash your screen / Đập nát màn hình: sledgehammer cracking the home screen.
2. 15 wild weapons / 15 vũ khí cực chất: gatling gun, flamethrower, laser, rocket crater.
3. Release the termites / Thả bầy mối: a swarm chewing holes in the screen.
4. Storms, bombs & meteors / Sấm sét, bom, thiên thạch: storm cloud with a bolt, bouncing bombs, meteor.
5. One tap, good as new / Một chạm, sạch như mới: the water gun washing damage away, phone stays safe.

The graphics show only what the free app does today; they make no promise about a future Pro
version. The home screen, wallpaper and app tiles in them are made up (no real app logos or brands).
