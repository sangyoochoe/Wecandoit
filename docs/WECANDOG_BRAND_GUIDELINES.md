# WECANDOG Brand and UI Typography

## Brand
- Product name: WECANDOG
- Tagline: YOU DREAM. AI BUILDS.
- Product positioning: an autonomous AI development agent and end-to-end app creation platform.
- Preserve the supplied bulldog mascot artwork as-is. Do not redraw, reinterpret, add/remove accessories, or alter its silhouette.
- Preserve the existing black, white, and neon-lime graffiti visual identity.

## Typography (approved)
Apply the user's exact font mapping:
| UI location | Font |
| --- | --- |
| Menus and categories | KCC 안창호체 (calligraphy-inspired feel) |
| Home screen section headings | KCC 안창호체 |
| Video titles | 페이퍼로지 Bold |
| Comments and descriptions | 페이퍼로지 |
| Existing logo | Use the approved bulldog graffiti image unchanged |

Do not substitute Anton, Black Han Sans, or Pretendard for these approved roles. The original logo is an image asset; do not recreate its lettering with a typeface.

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
- Verify the font files, exact family names, embedding/bundling method, and redistribution licenses before shipping. If the exact fonts cannot be obtained or licensed, report the blocker rather than silently substituting another font.
- Validate contrast, dynamic font scaling, and small-screen layouts.
