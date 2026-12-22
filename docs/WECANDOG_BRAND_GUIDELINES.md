# WECANDOG Brand and UI Typography

## Brand
- Product name: WECANDOG
- Tagline: YOU DREAM. AI BUILDS.
- Product positioning: an autonomous AI development agent and end-to-end app creation platform.
- Preserve the supplied bulldog mascot artwork as-is. Do not redraw, reinterpret, add/remove accessories, or alter its silhouette.
- Preserve the existing black, white, and neon-lime graffiti visual identity.

## Typography
The supplied graffiti lettering is a brand artwork treatment, not a suitable body/UI typeface. Keep the original lettering in the logo artwork. Use a readable display/body pairing in the application UI:
- English display headings: Anton (uppercase, short labels only).
- Korean display headings: Black Han Sans.
- Body text, forms, buttons, navigation, code, and long labels: Pretendard.
- Fallbacks: sans-serif.

Use the display faces sparingly for page titles, section headers, and short promotional labels. Do not use graffiti/display fonts for paragraphs, settings, code, accessibility labels, or dense controls. Keep typography scale and weight consistent across screens.

## UI tokens
- Background: near-black (#080A07)
- Surface: charcoal (#151914)
- Primary accent: neon lime (#B7FF00)
- Text: white (#F5F5F2)
- Secondary text: muted gray (#A6AAA0)
- Borders/focus: neon lime; maintain visible keyboard and accessibility focus.
- Reserve glow, paint drips, and spray textures for branding, hero areas, and selected emphasis. Keep core workflows clean and legible.

## Tagline
Use exactly: "YOU DREAM. AI BUILDS."

## Implementation guardrails
- Do not change app behavior, build configuration, package identity, or existing AI/build/test workflows as part of a visual rebrand.
- Keep the original mascot image as the source asset; use a crop/contain treatment rather than recreating the character.
- Verify font licensing and bundle font files locally before shipping; provide system fallbacks.
- Validate contrast, dynamic font scaling, and small-screen layouts.
