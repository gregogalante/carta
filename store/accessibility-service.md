# Play Console: accessibility service declaration

`isAccessibilityTool` is `false`: Carta is a screen comfort app, not a tool made primarily for people with
disabilities, so it shows a prominent disclosure and asks for consent.

Description:

Carta draws a paper texture, warm tint and dimming layer over the screen, only while the user has
switched it on. It uses the AccessibilityService API only to add that layer as a
TYPE_ACCESSIBILITY_OVERLAY window. With an ordinary overlay window, buttons in other apps protected by
filterTouchesWhenObscured ignore the user's taps. The service subscribes to no accessibility events,
cannot retrieve window content and performs no actions. No data is accessed, collected or shared.

Video: `accessibility-service.mp4` (upload as unlisted on YouTube and paste the link).
