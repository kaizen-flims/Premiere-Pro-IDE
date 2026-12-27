# Podium Air Android motion

## Reference

The motion model follows [Liquid Glass UI Menu](https://liquidglass.onemorethink.dev/docs/menu) and [Button](https://liquidglass.onemorethink.dev/docs/button). The component kit is MIT licensed. The overlay packages the attribution under `assets/licenses/liquid-glass.txt`.

The relevant [web sources](https://github.com/bilalgursen/liquid-glass/tree/main/src/components/liquid-glass) are `engine.ts` (blob bb7e6f7), `glass-popup.tsx` (3546ae5) and `glass-layer.tsx` (e7a75a3). Compare the Kotlin implementation in [elastic-motion.patch](../tools/elastic-motion.patch) with the [motion checks](../tests/GlassDynamicsTest.kt).

## Prompt adapted for Compose

Grow the menu from the measured button in window coordinates. Follow the default GlassMenu pace. Give the leading edge, length, cross edge and breadth their own springs. Keep the opening silhouette pill-shaped until the pace reaches 55 percent. Resolve into the chosen corner radius by 85 percent. Show the list through that moving outline. Let the lettering come into focus from 122 percent with a fixed anchor on the trigger side. Fade the rows over 120 ms on dismissal and carry the glass back to the original button. Preserve velocity when the user reverses a gesture.

Give player buttons the GlassButton touch response, including a slight pull in the finger's direction, stretch and spring return. Keep the player symbols free of radial overlays, glints and ripples. Preserve the real icon handoff, hit targets, haptics and accessibility. Use the existing Liquid Glass control settings. Respect reduced motion and reduced blur.

## Device checks

1. On Home, tap the profile picture and dismiss both by tapping outside and with Back. Check the closing position against the original avatar.
2. Open the player's three-dot menu on a short and tall screen. Verify the text stays legible as it settles and that a quick dismissal cannot activate an invisible row.
3. Press, hold, nudge, release and rapidly tap play or skip. Check the full player and both dock layouts. No disc should flash behind the symbol.
4. Repeat with animation disabled, reduced blur enabled and the Android font size increased.

The numerical checks cover spring trajectories and bounds. Pixel appearance and frame pacing depend on the Android compositor and device.
