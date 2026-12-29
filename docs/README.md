# The update page

GitHub Pages builds this folder into https://m3alw0rm.github.io/BakersBounty/ each time `main` changes.

## Add an update

1. Copy the newest file in `_posts/` and name it `YYYY-MM-DD-short-name.md`. The short name becomes the address. A date in the future hides the post until the site is next built after that date.
2. Put its pictures and clips in `assets/updates/short-name/`.
3. Fill in the top part. The home page uses it:
   - `title`: what the player can now do
   - `description`: one or two sentences
   - `image`: a picture, also shown when the link is shared
   - `image_alt`: what the picture shows
   - `video`: optional, a short silent .mp4 that loops
   - `why`: one or two sentences on why the change was made
4. Write for players: what is new, how to do it, then what changes in an existing world.

Record pictures made or staged with AI in `AI_ASSETS.md`.

## See it before merging

    gem install jekyll -v 3.10.0
    gem install webrick kramdown-parser-gfm jekyll-feed jekyll-seo-tag
    jekyll serve --source docs --destination build/site

Then open http://localhost:4000/BakersBounty/.
