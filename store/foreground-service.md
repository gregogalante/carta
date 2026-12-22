# Play Console: foreground service declaration (specialUse)

Description:

Carta draws a paper texture, warm tint and dimming layer over the screen, only while the user has
switched it on. The foreground service keeps that visible layer alive; without it Android removes
the layer when it reclaims the app's process. It starts from the user's tap (app or widget) or
restores that choice after a reboot, and stops as soon as the effects are switched off. No other
foreground service type covers a persistent on-screen visual filter.

Video: `foreground-service.mp4` (upload as unlisted on YouTube and paste the link).
