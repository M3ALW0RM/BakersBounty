# The Kith & Kitchen page

GitHub Pages builds this folder into https://m3alw0rm.github.io/BakersBounty/ each time `main` changes. It is made like a cooking magazine (Benji's idea): the home page is the cover, `/mods/` is an illustrated plate with one picture for each mod, and each mod has a page set like one in The Joy of Cooking. It should be calming and show lots of pictures.

## Put in an artist's picture

Every picture of the cover, the plate and the mod pages is listed in `_data/art.yml`. To replace one:

1. Put the new file in `assets/art/`. JPG, PNG, WebP and SVG all work. Give it a new name, or browsers may show the old picture for a while.
2. Write its path after `file`, say what it shows after `alt`, and add the artist's name after `by`. The name is then shown with the picture.
3. Delete the old file if nothing else uses it, and mark it as removed in `AI_ASSETS.md`.

The title and all text are real text on top of the pictures, so leave them out of the art.

| Picture | Shape | Good size | To know |
|---|---|---|---|
| `cover` | 3 wide by 4 high | 1500 x 2000 | Fills the whole cover. Keep it calm in the top quarter (title), on the left down to 40% (headline), and in both bottom corners (labels) |
| One for each mod, such as `bakers-bounty` | About 5 wide by 3 high | 1400 wide | Transparent background, with the shadow in the picture. On the plate and at the top of the mod's page |
| Drawings | Any, wider than high is best | 1000 wide | Black lines on a transparent background. Shown up to 230 pixels high |
| Photos (`photo-...`) | 16 wide by 9 high | 1280 x 720 | From the game. The `alt` text is also the caption |

The pictures there now are stand-ins that Claude made with a script, and screenshots. The border of the plate is `assets/border.svg`, 60 x 60 with corners and sides of 20.

## Keep a mod's page right

Everything on it is in the top part of `_mods/<mod>.md`. Change a line when a pull request makes it wrong or adds something big enough for its own entry. Small changes and fixes need nothing here.

- `cover`: a few words for the top of the cover. There is room for four mods.
- `lead` and `note`: what the mod is, and what it needs.
- `adds`: what the mod adds. Each has a `title`, a sentence or two as `text`, and a drawing as `art` (its name in `_data/art.yml`). `take` is a list of ingredients or parts in bold, and `then` is the text after it.
- `with`: what other mods do to this one, one entry for each combination, with `mods`, `text` and `art`. Something that connects two mods goes on both their pages.
- `plates`: screenshots for the bottom of the page.

Use pictures there are already, or a screenshot, when there is no drawing yet.

A new mod needs `_mods/<mod>.md`, a picture of the same name in `_data/art.yml`, and a place in the `with` of the others. The cover and the plate pick it up by themselves.

## Posts are for milestones only

Benji's rule: no posts for single features or fixes. These are the only occasions:

1. **First download:** everything playable, tested with sounds and two players.
2. **Baker's Bounty complete:** the Kneading Table, more breads and the baking book.
3. **Plant Plenitude complete:** enough plants to fill a garden, about six.
4. **Feasts and regional dishes** in Foodways.
5. **Each new mod,** when it is first playable.

A post is `_posts/YYYY-MM-DD-short-name.md` with `milestone: true`, `title`, `description`, `image`, `image_alt` and optionally `video` at the top. The newest one is the headline on the cover. Without one, `headline` in `index.html` is. Pictures go in `assets/updates/short-name/`. Older posts are only listed under All updates.

Record pictures made or staged with AI in `AI_ASSETS.md`.

## See it before merging

    gem install jekyll -v 3.10.0
    gem install webrick kramdown-parser-gfm jekyll-feed jekyll-seo-tag
    jekyll serve --source docs --destination build/site

Then open http://localhost:4000/BakersBounty/.
