# The Kith & Kitchen page

GitHub Pages builds this folder into https://m3alw0rm.github.io/BakersBounty/ each time `main` changes. The home page has a button for each mod, and each mod has a page with what it adds and what it does together with the others.

## Keep a mod's page right

Everything on it is in the top part of `_mods/<mod>.md`. Change a line when a pull request makes it wrong or adds something big enough for its own entry. Small changes and fixes need nothing here. Use pictures there are already, unless the old one is wrong.

- `adds`: what the mod adds, each with a title, a sentence or two and a picture. `wide: true` is for very wide pictures.
- `with`: what other mods do to this one, one entry for each combination. Something that connects two mods goes on both their pages.

A new mod needs `_mods/<mod>.md`, its icon as `assets/mods/<mod>.png` (both with the same name) and a place in the `with` of the others.

## Posts are for milestones only

Benji's rule: no posts for single features or fixes. These are the only occasions:

1. **First download:** everything playable, tested with sounds and two players.
2. **Baker's Bounty complete:** the Kneading Table, more breads and the baking book.
3. **Plant Plenitude complete:** enough plants to fill a garden, about six.
4. **Feasts and regional dishes** in Foodways.
5. **Each new mod,** when it is first playable.

A post is `_posts/YYYY-MM-DD-short-name.md` with `milestone: true`, `title`, `description`, `image`, `image_alt` and optionally `video` at the top. It then shows on the home page. Pictures go in `assets/updates/short-name/`. Older posts are only listed under All updates.

Record pictures made or staged with AI in `AI_ASSETS.md`.

## See it before merging

    gem install jekyll -v 3.10.0
    gem install webrick kramdown-parser-gfm jekyll-feed jekyll-seo-tag
    jekyll serve --source docs --destination build/site

Then open http://localhost:4000/BakersBounty/.
