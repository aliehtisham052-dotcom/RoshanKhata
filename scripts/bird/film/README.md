# The film and the pack

`pictures/` holds the owner's own pictures of the bird (with `places.txt`, where each stands on the drawing). `film/` cuts them into layers, moves them and
makes both the approved film (31 Dec 2026) and `app/src/main/assets/hudhud/bird.pack`, which the phone and the computer draw him from.

    cd scripts/bird/film && python3 export.py      # writes bird.pack; copy it to app/src/main/assets/hudhud/

The walk's frames (`w/w000.png` ...) are rendered from the owner's 3D model and are not kept here: without them only the walk cannot be made again.
