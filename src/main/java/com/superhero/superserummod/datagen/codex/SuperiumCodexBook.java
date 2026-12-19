package com.superhero.superserummod.datagen.codex;

import com.klikli_dev.modonomicon.api.datagen.SingleBookSubProvider;
import com.klikli_dev.modonomicon.api.datagen.book.BookModel;
import com.superhero.superserummod.SuperSerumMod;
import com.superhero.superserummod.compat.codex.CodexPages;
import com.superhero.superserummod.registry.ModItems;
import java.util.function.BiConsumer;
import net.minecraft.world.item.Items;

public class SuperiumCodexBook extends SingleBookSubProvider {
  public SuperiumCodexBook(BiConsumer<String, String> lang) {
    super("superium_codex", SuperSerumMod.MODID, lang);
  }

  @Override
  protected void registerDefaultMacros() {}

  @Override
  protected BookModel additionalSetup(BookModel book) {
    return book
      .withGenerateBookItem(false)
      .withCustomBookItem(modLoc("superium_codex"))
      .withAutoAddReadConditions(true);
  }

  @Override
  protected String bookName() {
    return "The Superium Codex";
  }

  @Override
  protected String bookTooltip() {
    return "Everything known about Superium and the serums made from it.";
  }

  @Override
  protected void generateCategories() {
    add(
      new CodexCategory(
        this,
        "getting_started",
        "Getting Started",
        ModItems.RAW_SUPERIUM.get(),
        new String[] { "_o_p_c_" },
        c -> {
          var ore = c
            .entry(
              "ore",
              "Superium Ore",
              "Where it all begins",
              ModItems.RAW_SUPERIUM.get()
            )
            .text(
              "Superium Ore",
              "A rare purple ore found deep underground, most often far below sea level. It also comes in a deepslate variant. Mine it with an iron pickaxe or better to get **Raw Superium**."
            )
            .spotlight(
              ModItems.SUPERIUM_ORE.get(),
              "Look for it from the bottom of the world up to around Y 16. Only a few veins generate per chunk."
            )
            .generate('o');
          var powder = c
            .entry(
              "powder",
              "Superium Powder",
              "Crushing the raw ore",
              ModItems.SUPERIUM_POWDER.get()
            )
            .after(ore)
            .spotlight(
              ModItems.SUPERIUM_POWDER.get(),
              "Raw Superium is useless until it's crushed. A **Hydraulic Press** turns one Raw Superium into two Superium Powder."
            )
            .crafting(
              "The press is the first machine you should build.",
              "hydraulic_press"
            )
            .generate('p');
          c
            .entry(
              "catalyst",
              "Superium Catalyst",
              "Making the powder react",
              ModItems.SUPERIUM_CATALYST.get()
            )
            .after(powder)
            .crafting(
              "The catalyst makes powder dissolve in water. You'll need it to mix Superium Solution.",
              "superium_catalyst"
            )
            .generate('c');
        }
      )
        .generate()
    );

    add(
      new CodexCategory(
        this,
        "components",
        "Components",
        ModItems.IRON_GEAR.get(),
        new String[] { "_g_w_h_", "_______", "_s_m_i_", "___v___" },
        c -> {
          var gear = c
            .entry(
              "gear",
              "Iron Gear",
              "Moving parts",
              ModItems.IRON_GEAR.get()
            )
            .crafting("Used in almost every machine.", "iron_gear")
            .generate('g');
          var coil = c
            .entry("coil", "Copper Coil", "Wiring", ModItems.COPPER_COIL.get())
            .crafting("Carries power through machines.", "copper_coil")
            .generate('w');
          c
            .entry(
              "heating",
              "Heating Element",
              "Heat",
              ModItems.HEATING_ELEMENT.get()
            )
            .after(coil)
            .crafting(
              "Needed by machines that cook or dissolve things.",
              "heating_element"
            )
            .generate('h');
          c
            .entry(
              "piston",
              "Pressure Piston",
              "Force",
              ModItems.PRESSURE_PISTON.get()
            )
            .after(gear)
            .crafting(
              "The business end of the Hydraulic Press.",
              "pressure_piston"
            )
            .generate('s');
          c
            .entry(
              "casing",
              "Machine Casing",
              "The frame",
              ModItems.MACHINE_CASING.get()
            )
            .after(gear)
            .crafting(
              "Every machine is built around a casing.",
              "machine_casing"
            )
            .generate('m');
          c
            .entry(
              "circuit",
              "Superium Circuit",
              "The brain",
              ModItems.SUPERIUM_CIRCUIT.get()
            )
            .after(coil)
            .crafting(
              "Controls the more advanced machines.",
              "superium_circuit"
            )
            .generate('i');
          c
            .entry(
              "vial",
              "Glass Vial",
              "Holding serum",
              ModItems.GLASS_VIAL.get()
            )
            .crafting(
              "Serums are poured into vials by the Centrifuge.",
              "glass_vial"
            )
            .generate('v');
        }
      )
        .generate()
    );

    add(
      new CodexCategory(
        this,
        "machines",
        "Machines",
        ModItems.HYDRAULIC_PRESS.get(),
        new String[] { "_p_m_c_f_" },
        c -> {
          var press = c
            .entry(
              "press",
              "Hydraulic Press",
              "Crushing",
              ModItems.HYDRAULIC_PRESS.get()
            )
            .text(
              "Hydraulic Press",
              "Burns furnace fuel to crush **Raw Superium** into two **Superium Powder**."
            )
            .crafting("", "hydraulic_press")
            .machine(CodexPages.PRESSING, "", "pressing/superium_powder")
            .generate('p');
          var mixer = c
            .entry("mixer", "Mixer", "Dissolving", ModItems.MIXER.get())
            .after(press)
            .text(
              "Mixer",
              "Mixes 2 Superium Powder and 1 Superium Catalyst into 250 mB of water to make 250 mB of **Superium Solution**. Pipe or bucket water in."
            )
            .crafting("", "mixer")
            .machine(CodexPages.MIXING, "", "mixing/superium_solution")
            .generate('m');
          var crystallizer = c
            .entry(
              "crystallizer",
              "Crystallizer",
              "Refining",
              ModItems.CRYSTALLIZER.get()
            )
            .after(mixer)
            .text(
              "Crystallizer",
              "Slowly grows 250 mB of Superium Solution into one **Refined Superium** crystal."
            )
            .crafting("", "crystallizer")
            .machine(
              CodexPages.CRYSTALLIZING,
              "",
              "crystallizing/refined_superium"
            )
            .generate('c');
          c
            .entry(
              "centrifuge",
              "Centrifuge",
              "Serum making",
              ModItems.CENTRIFUGE.get()
            )
            .after(crystallizer)
            .text(
              "Centrifuge",
              "Spins **Refined Superium**, a **Glass Vial** and a **modifier** into a serum. The modifier decides which power the serum gives. See the Serums section."
            )
            .crafting("", "centrifuge")
            .machine(
              CodexPages.CENTRIFUGING,
              "The modifier decides the power.",
              "centrifuging/flight",
              "centrifuging/super_speed"
            )
            .generate('f');
        }
      )
        .generate()
    );

    add(
      new CodexCategory(
        this,
        "serums",
        "Serums",
        ModItems.SUPERIUM_SERUM.get(),
        new String[] { "_s_i_", "_b_n_", "_w___" },
        c -> {
          var serum = c
            .entry(
              "serum",
              "Superium Serum",
              "Choosing a power",
              ModItems.SUPERIUM_SERUM.get()
            )
            .text(
              "Modifiers",
              "Put one of these in the Centrifuge's modifier slot:\\\\- Phantom Membrane: **Flight**\\\\- Sugar: **Super Speed**\\\\- Rabbit's Foot: **Super Jump**\\\\- Blaze Powder: **Super Strength**\\\\- Eye of Ender: **Laser Eyes**"
            )
            .machine(
              CodexPages.CENTRIFUGING,
              "",
              "centrifuging/flight",
              "centrifuging/super_speed"
            )
            .machine(
              CodexPages.CENTRIFUGING,
              "",
              "centrifuging/super_jump",
              "centrifuging/super_strength"
            )
            .machine(
              CodexPages.CENTRIFUGING,
              "",
              "centrifuging/laser_eyes",
              "centrifuging/swarm"
            )
            .generate('s');
          c
            .entry(
              "injector",
              "Injector",
              "Taking the serum",
              ModItems.INJECTOR.get()
            )
            .after(serum)
            .crafting(
              "Hold a serum in your offhand and use the Injector to inject it.",
              "injector"
            )
            .generate('i');
          var botch = c
            .entry(
              "botching",
              "Botched Serums",
              "When it goes wrong",
              Items.FERMENTED_SPIDER_EYE
            )
            .after(serum)
            .text(
              "Botching",
              "Every serum has a small chance to come out **botched**. Injecting one gives you nasty effects instead of a power.\\\\You can only hold **3 powers**. Injecting a fourth overloads your body, and that counts as a botch too."
            )
            .generate('b');
          c
            .entry(
              "neutralizer",
              "Neutralizer",
              "Starting over",
              ModItems.NEUTRALIZER_SERUM.get()
            )
            .after(botch)
            .text(
              "Neutralizer",
              "Centrifuge Refined Superium with a **Milk Bucket**. It never botches. Injecting it removes **all** your powers and clears every effect."
            )
            .machine(CodexPages.CENTRIFUGING, "", "centrifuging/neutralizer")
            .generate('n');
          c
            .entry(
              "swarm",
              "Swarm Serum",
              "The rarest serum",
              ModItems.SWARM_CATALYST.get()
            )
            .after(serum)
            .crafting(
              "The Swarm Catalyst needs a **Nether Star**, six **Echo Shards** and two **Totems of Undying**.",
              "swarm_catalyst"
            )
            .text(
              "Swarm Serum",
              "Centrifuge Refined Superium with a **Swarm Catalyst** as the modifier. It botches far more often than other serums, so a failed batch costs you the catalyst."
            )
            .generate('w');
        }
      )
        .generate()
    );

    add(
      new CodexCategory(
        this,
        "powers",
        "Powers",
        Items.FEATHER,
        new String[] { "_k_f_j_", "___s_t_", "___a_l_", "_____w_" },
        c -> {
          var keys = c
            .entry("keys", "Using Powers", "Power slots", Items.LEVER)
            .text(
              "Power Slots",
              "Each power you own takes a slot. Press **Z**, **V** or **B** to toggle slot 1, 2 or 3. You can change these keys in Controls."
            )
            .generate('k');
          c
            .entry(
              "flight",
              "Flight",
              "Take to the skies",
              Items.PHANTOM_MEMBRANE
            )
            .after(keys)
            .text(
              "Flight",
              "Toggle flight to take off. Sprint while flying to go **supersonic**. You tuck in tight enough to fit through 1-block gaps. Dive and you'll slowly tip into a nosedive."
            )
            .generate('f');
          var speed = c
            .entry("speed", "Super Speed", "Faster than anything", Items.SUGAR)
            .after(keys)
            .text(
              "Speed Levels",
              "Super Speed has **10 levels**. Use **=** and **-**, or hold **Left Alt** and scroll.\\\\At high levels you can run on water (and from level 6, across **lava**), run up walls, ram mobs out of your way and dodge attacks."
            )
            .generate('s');
          c
            .entry(
              "abilities",
              "Speed Abilities",
              "The speed wheel",
              Items.LIGHTNING_ROD
            )
            .after(speed)
            .text(
              "The Wheel",
              "Hold **R** to open the wheel and pick an ability. Tap **R** to use it again.\\\\- **Phasing**: run through blocks\\\\- **Time Remnant**: call a copy of yourself from the future. *Careful: now and then something else comes through the portal*\\\\- **Lightning**: throw a bolt\\\\- **Tornado**: whip up a vortex\\\\- **Rewind**: race back through the last 5 seconds and heal"
            )
            .generate('a');
          c
            .entry("jump", "Super Jump", "Launch yourself", Items.RABBIT_FOOT)
            .after(keys)
            .text(
              "Super Jump",
              "Hold the power's key to **charge**: you crouch and a bar fills over 1.5 seconds. Let go to launch. A tap jumps about 4 blocks, a full charge about 40, pushing you the way you look.\\\\You take **no fall damage** after a super jump, and landing from high up sends out a **shockwave** that knocks mobs back."
            )
            .generate('j');
          c
            .entry(
              "strength",
              "Super Strength",
              "Lift anything",
              Items.BLAZE_POWDER
            )
            .after(keys)
            .text(
              "Power Mode",
              "Toggle Super Strength on to hit much harder, knock mobs further and mine **3x faster**."
            )
            .text(
              "Lifting and Throwing",
              "With it on and an **empty hand**, right-click a mob to lift it. Small mobs go in your arms, medium ones on your shoulders, big ones over your head.\\\\Right-click again to **throw** it where you look. It gets hurt when it hits something. Bosses and players can't be lifted."
            )
            .text(
              "Ground Slam",
              "**Sneak while falling** to slam into the ground. You take no fall damage, and the shockwave hits everything around you."
            )
            .generate('t');
          c
            .entry("laser", "Laser Eyes", "Burning gaze", Items.ENDER_EYE)
            .after(keys)
            .text(
              "Laser Eyes",
              "Hold the key to fire two beams from your eyes, up to 32 blocks. They burn and **set mobs on fire**, and slowly melt **glass, leaves and ice**.\\\\The bar next to the power shows the **heat**. Fire for too long and your eyes **overheat**: the beams cut out until they cool down."
            )
            .generate('l');
          c
            .entry(
              "swarm",
              "Swarm",
              "Become the swarm",
              ModItems.SWARM_CATALYST.get()
            )
            .after(keys)
            .text(
              "Swarm",
              "Toggle Swarm and your skin pops out into cubes: you become a living voxel version of yourself. Run and you shed voxels, land hard and you splash.\\\\- **Sneak**: fold into a cube that fits through 1-block holes\\\\- Walk into bars, fences, doors or slabs to **squeeze** through\\\\- **H**: crawl along walls and ceilings\\\\- **J**, aim, **J**: fly up to 50 blocks and rebuild there\\\\- **Left click** a mob: smother it\\\\Arrows pass through you, falls do half damage, and neither falls nor explosions can kill you."
            )
            .generate('w');
        }
      )
        .generate()
    );
  }
}
