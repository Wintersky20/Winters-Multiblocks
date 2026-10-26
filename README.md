# Winters' Multiblocks (wsmb) - Forge 1.12.2

Standalone, JSON-driven multiblock machine framework. **Does not need or touch Techguns.**
JEI and GroovyScript are optional soft dependencies.

## Build
Requires JDK 17+ to run Gradle (a Java 8 toolchain is auto-provisioned) and internet access.

    gradle wrapper --gradle-version 8.5     # once, generates gradlew + wrapper jar
    ./gradlew build                         # jar in build/libs/
    ./gradlew runClient                     # dev client

Copy the jar to `mods/`. Optionally add JEI and GroovyScript (+ MixinBooter) jars.
Dependency coordinates live in `gradle.properties` (`jei_version`, `groovyscript_version`);
set `enable_groovyscript = false` to build without the script bridge.

## First start
`config/wsmb/` is created with `wsmb.cfg` and `wsmb_multiblocks/` containing 5 examples
(crusher, furnace, metal_press, chemical_mixer, assembler). Craft **Machine Casings** (iron ring around iron bars),
**Ports** (casing + hopper) and a controller (iron/casing ring around a redstone block), build the shape, right-click the controller.
Failed structures tell you which block is wrong and where.

## Machine JSON
See `src/main/resources/assets/wsmb/examples/*.json`. Keys (snake_case):

- `id` (a-z0-9_), `display_name`, `enabled`, `type` (behavior id, default `wsmb:processing`)
- `controller`: `registry_name`, `hardness`, `resistance`, `light_level`
- `structure`: `layers` (bottom -> top; each layer = rows back -> front; each row = left -> right as seen from the front),
  `legend` (char -> `"modid:block"`, `"modid:block[prop=value]"`, array of alternatives, `"*"` any, `"air"`, `"controller"`),
  `orientation` (`facing` | `any`). A space in a row is ignored. Exactly one `controller` symbol.
- `machine`: `item_inputs`, `item_outputs`, `fluid_inputs`, `fluid_outputs`, `tank_capacity`, `energy_capacity`,
  `energy_max_receive`, `energy_per_tick`, `default_duration`, `check_interval`
- `gui` (all optional, auto layout otherwise): `texture`, `width`, `height`, `item_inputs[{x,y}]`, `item_outputs`,
  `fluid_inputs[{x,y,w,h}]`, `fluid_outputs`, `progress_bar{x,y,w,h,u,v}`, `energy_bar`, `status{x,y}`, `player_inventory_x/y`
- `jei`: `enabled`, `title`
- `recipes` (optional built-in): `inputs[{item,count,meta,nbt}|{ore,count}]`, `outputs[]`, `fluid_inputs[{fluid,amount}]`,
  `fluid_outputs[]`, `duration`, `energy_per_tick`, `id`

Invalid files, duplicate ids and bad recipes are logged with `[wsmb]` and skipped; the game keeps running.
Machines with `energy_capacity > 0` need an external FE source (exposed on controller and ports); others run without power.

## Documented reference file
On every start `config/wsmb/wsmb_all_options_example.jsonc` is rewritten: a complete machine with **every** option
commented (structure legend, power, fuel, upgrades, GUI, JEI, 3D model, recipes, GroovyScript). Copy it into
`config/wsmb/wsmb_multiblocks/` as a `.json` file to start a new machine (it ships with `"enabled": false`).

## Power: FE, solid fuel, or both
`"power": {"mode": "none" | "energy" | "fuel" | "both", "fuel_slots": 1, "fuel_consumption": 1.0, "fuel_burn_multiplier": 1.0,
"use_vanilla_fuels": true, "fuels": [{"item": "minecraft:blaze_rod", "burn_time": 4800}]}`.
Fuel burns only while the machine works. Coal, charcoal, logs, planks... work out of the box (anything with a furnace burn time,
from any mod); `fuels` adds or overrides entries. Hoppers/ports can insert fuel. `both` uses FE when the buffer can pay, else fuel.

## Upgrade slots
`"upgrades": {"slots": 1, "stack_limit": 1, "items": [{"item": "minecraft:flint", "output": 1.5}, {"item": "mod:augment", "meta": 3, "speed": 1.5, "energy": 0.8}]}`.
Slots appear directly under the progress bar (fuel slots sit in the left column under the energy bar). Hoppers, pipes and ports can never reach them. `speed`, `energy` (FE and fuel use) and `output`
(item/fluid yield) multiply. Any item of any mod works (registry name, meta, nbt, or ore dictionary).

## Recipes from the GUI
Clicking the progress arrow in a machine GUI opens that machine's recipes in JEI (always on, needs JEI).

## 3D models (OBJ / JSON) like Immersive Engineering
Add a `render` block to a machine JSON:

    "render": { "model": "wsmb:machine/crusher.obj", "hide_structure": true,
                "offset": [0, 0, 0], "scale": 1.0, "flip_v": true }

- `model`: `.obj` (needs the `.mtl` next to it) or a vanilla JSON block model, resolved as `assets/<domain>/models/<path>`.
  Ship models in a resource pack / the `resources` folder of your modpack; textures must be in the block atlas (`assets/<domain>/textures/blocks/`).
- **Model space**: 1 unit = 1 block, origin = the minimum corner of the *controller* block, machine front = SOUTH (+Z),
  +X = to the right when you look at the front. The model rotates with the controller automatically.
  See `assets/wsmb/models/machine/crusher.obj` (3x3x3 crusher, controller at the front middle).
- `hide_structure: true`: while formed, every structure block is swapped for an invisible proxy that remembers the original block
  (same hardness, drops and pick-block). Breaking any part dismantles the machine and restores all original blocks.
  Blocks that own a tile entity (chests, furnaces ...) are never swapped. Use `false` to only overlay the model.
- If a model fails to load the log shows `[wsmb] ... cannot load model` and the normal controller block is shown again.

`config/wsmb/wsmb_multiblocks/crusher.json` is only generated when the folder is empty, so existing installs must add the
`render` block (copy it from `src/main/resources/assets/wsmb/examples/crusher.json`) or delete the folder to regenerate.

**Dedicated servers:** clients also need the machine JSON files (GUI layout, structure, models) - ship `config/wsmb/` in your modpack.

Pointing at any part of a hidden-structure machine shows (and picks) the controller, so overlays display the machine's name.
Right-clicking *any* block of a formed structure opens the GUI (`openGuiFromStructure` in `wsmb.cfg`; sneak + item in hand bypasses).

## GroovyScript
`mods.wsmb.<machine_id>.recipeBuilder()...register()`, `.modify(id)`, `.remove(id)`, `.removeByInput/Output(...)`, `.removeAll()`.
See `examples/groovy/wsmb_example.groovy`. Script changes are undone on `/gs reload` and JEI is refreshed.

### GroovyScript bridge
The bridge (`wsmb/integration/groovyscript`) targets the GroovyScript 1.x API (`GroovyPlugin`, `VirtualizedRegistry`,
`IIngredient`, `GroovyLog`). It could not be compile-tested while this project was generated. If your GroovyScript version
differs (constructor of `VirtualizedRegistry`, plugin discovery), adjust only those 3 small classes.

## Java API (other mods)
`wsmb.api.WSMBApi`: `registerMachine(MachineDefinition)` (call in preInit), `registerBehavior(id, IMachineBehavior)`,
`registerRecipe(IMachineRecipe)`, `recipeBuilder(machineId)`. Custom recipe types implement `IMachineRecipe`;
custom logic implements `IMachineBehavior` and is selected with `"type": "modid:name"`.
`wsmb.multiblock.StructureValidator` is reusable on its own.

## Design notes
- Inputs are consumed only on completion and only if outputs fit -> no item loss on stall/unform/script reload.
- Structure is re-checked every `structureCheckInterval` ticks (default 20) and on right-click.
- Server authoritative; GUI state is synced through container properties; formed state through the block state.
- Not yet implemented: custom recipe-type JEI layouts, structure ghost preview, wrench/rotation tools.
