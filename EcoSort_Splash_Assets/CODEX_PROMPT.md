# EcoSort — A Hug for a Greener World

Implement the approved 5.2-second cold-start splash in the existing Kotlin/Jetpack Compose app. Inspect AndroidManifest, WelcomeActivity, existing home flow, Compose versions and theme first. Do not add login, change Firebase, or modify existing features. Use the supplied storyboard, timeline and sprites.

## Assets
The PNG crops are draft key poses, not production-ready frame sequences. Inspect alpha edges, neighbouring fragments, baked effects and labels; clean or recrop from references where needed. Normalize scale and ground/face anchors; never stretch sprites to fit. Keep the original clay appearance. Copy selected cleaned assets to drawable-nodpi with valid Android names. Keep reference sheets outside packaged resources.

## Implementation
Use AndroidX SplashScreen if compatible, then a Compose overlay in the existing launcher activity where possible. Match native background to cream splash. Use a single monotonic timeline with Animatable/keyframes and graphicsLayer, independent prop trajectories and Canvas particles. Animate the sprout, bin jump with squash/stretch, bottle/can/cardboard arcs into the open bin, Earth peek and approach, hug poses, and subtle breathing. Treat hug poses as key poses: use aligned transforms and short crossfades, not rapid unaligned frame swaps. The recycling props are symbolic, not disposal guidance. Reveal EcoSort and “Sort smarter. Recycle better. Live greener.” at 4s. From 4.5s animate the final hug into the existing welcome/home hero bounds if present; otherwise fade smoothly into the existing destination. Match the original reference pose and background; avoid visible rectangular image edges. No black frame.

Keep the animation modular, with a splash composable, timeline/controller, particles and transition. Play once per cold launch, not on resume or rotation; support tap to skip and reduced-motion/disabled animator settings. Keep startup offline and independent of Firebase. Cancel animations on disposal, prevent duplicate navigation and preserve existing back stack. Decode assets efficiently, avoid per-frame allocations, adapt to insets and screen sizes. Target 60fps, do not claim it without measurement.

## Delivery
First report inspected architecture and asset issues, then implement and run Gradle build/tests. Verify cold launch, warm resume, rotation, skip, offline, reduced motion, existing navigation and several screen sizes. Report changed files, actual build results, and remaining visual limitations. Do not claim a tested animation if no emulator/device is available.
