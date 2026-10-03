# Bloom · Fun facts

One fact appears on the done screen after a session, picked to fit the program.

**Style.** Short (two sentences at most), plain, direct and positive. Numbers are welcome. Never talk about death or illness: a warm, slightly loose wording beats a precise but grim one. The source of each fact is for checking only and never shows in the app.

## Where the facts are

The facts themselves now live in `content/funfacts.yaml`, one list per program (`morning` is Wake, `autogenic` is Settle), each with its source and whether the source was checked against the original. `tools/build_content.py` puts only the texts into the app. Facts marked `checked: false` still need a look at the original source. Most citations were confirmed by a search, the claims themselves not yet.
