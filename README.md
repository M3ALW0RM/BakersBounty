# Kith & Kitchen: Baker's Bounty

A Minecraft mod for 1.21.1 on NeoForge where bread is made by hand, from the field to the fire. What each mod adds is on the [Kith & Kitchen page](https://m3alw0rm.github.io/BakersBounty/).

This repository holds these mods:

- **Kith & Kitchen: Baker's Bounty** (`bakersbounty`): grains, dough and bread.
- **Kith & Kitchen: Plant Plenitude** (`kithplants`, in `plants/`): plants that can be bred to suit your home. Optional.
- **Foodways** (`foodways`, in `foodways/`): the shared food rules under both. Both need it, and it has its own jar.

`./gradlew build` makes one jar for each: in `build/libs`, `plants/build/libs` and `foodways/build/libs`.

Installation information
=======

This template repository can be directly cloned to get you started with a new
mod. Simply create a new repository cloned from this one, by following the
instructions provided by [GitHub](https://docs.github.com/en/repositories/creating-and-managing-repositories/creating-a-repository-from-a-template).

Once you have your clone, simply open the repository in the IDE of your choice. The usual recommendation for an IDE is either IntelliJ IDEA or Eclipse.

If at any point you are missing libraries in your IDE, or you've run into problems you can
run `gradlew --refresh-dependencies` to refresh the local cache. `gradlew clean` to reset everything 
{this does not affect your code} and then start the process again.

Mapping Names:
============
By default, the MDK is configured to use the official mapping names from Mojang for methods and fields 
in the Minecraft codebase. These names are covered by a specific license. All modders should be aware of this
license. For the latest license text, refer to the mapping file itself, or the reference copy here:
https://github.com/NeoForged/NeoForm/blob/main/Mojang.md

Additional Resources: 
==========
Community Documentation: https://docs.neoforged.net/  
NeoForged Discord: https://discord.neoforged.net/
