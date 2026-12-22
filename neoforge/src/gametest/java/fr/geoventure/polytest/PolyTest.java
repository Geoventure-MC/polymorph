package fr.geoventure.polytest;

import com.illusivesoulworks.polymorph.api.PolymorphApi;
import com.illusivesoulworks.polymorph.common.network.client.CPacketPersistentRecipeSelection;
import com.illusivesoulworks.polymorph.common.network.client.CPacketPlayerRecipeSelection;
import com.illusivesoulworks.polymorph.common.util.ServerRecipes;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tests du portage 26.3, sur un vrai serveur. Jamais empaquetés dans le mod. */
@Mod("polytest")
public class PolyTest {

  static final Logger LOG = LoggerFactory.getLogger("polytest");
  private static final BlockPos FURNACE = new BlockPos(3, 100, 3);
  private static final BlockPos CRAFTER = new BlockPos(6, 100, 3);
  private int ticks = -1;
  private int ok;
  private int ko;
  private FakePlayer player;
  private ServerLevel level;
  private int scene = -1;

  public PolyTest() {
    NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> event.getDispatcher().register(
        Commands.literal("polytest").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
            .then(Commands.literal("run").executes(c -> {
              this.level = c.getSource().getServer().overworld();
              this.ticks = 0;
              this.ok = this.ko = 0;
              return 1;
            })).then(Commands.literal("conflits").executes(c -> {
              conflicts(c.getSource().getServer().overworld());
              return 1;
            }))));
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
      if (this.ticks >= 0) {
        try {
          this.step(this.ticks++);
        } catch (Throwable t) {
          LOG.error("POLYTEST exception au pas {}", this.ticks - 1, t);
          this.ko++;
        }
      }
      if (Boolean.getBoolean("polytest.scene")) {
        this.scene(event.getServer());
      }
    });
  }

  private void check(String name, Item expected, ItemStack actual) {
    if (actual.is(expected)) {
      this.ok++;
      LOG.info("POLYTEST OK {} -> {}", name, actual);
    } else {
      this.ko++;
      LOG.error("POLYTEST ECHEC {} : attendu {}, obtenu {}", name, expected, actual);
    }
  }

  private void check(String name, boolean condition, Object detail) {
    if (condition) {
      this.ok++;
      LOG.info("POLYTEST OK {} ({})", name, detail);
    } else {
      this.ko++;
      LOG.error("POLYTEST ECHEC {} ({})", name, detail);
    }
  }

  private static Identifier id(String path) {
    return Identifier.fromNamespaceAndPath("polytest", path);
  }

  private void select(String path) {
    this.player.tickCount++;
    CPacketPlayerRecipeSelection.handle(new CPacketPlayerRecipeSelection(id(path)), this.player);
  }

  private void selectBlock(AbstractContainerMenu menu, String path) {
    this.player.containerMenu = menu;
    CPacketPersistentRecipeSelection.handle(new CPacketPersistentRecipeSelection(id(path)),
        this.player);
  }

  private static ItemStack of(Item item, int count) {
    return new ItemStack(item, count);
  }

  private void step(int t) {
    switch (t) {
      case 0 -> {
        this.player = new FakePlayer(this.level,
            new GameProfile(UUID.fromString("11111111-2222-3333-4444-555555555555"), "PolyTest"));
        this.player.setPos(0, 100, 0);
        this.level.setChunkForced(0, 0, true);
        this.players();
      }
      case 40 -> this.placeFurnace("sans choix");
      case 300 -> {
        AbstractFurnaceBlockEntity be = (AbstractFurnaceBlockEntity) this.level.getBlockEntity(FURNACE);
        ItemStack out = be.getItem(2);
        check("four sans choix : un résultat", out.is(Items.DIAMOND) || out.is(Items.EMERALD), out);
        this.furnace(be, "smelting_a");
      }
      case 560 -> {
        AbstractFurnaceBlockEntity be = (AbstractFurnaceBlockEntity) this.level.getBlockEntity(FURNACE);
        check("four, choix A", Items.DIAMOND, be.getItem(2));
        this.furnace(be, "smelting_b");
        // Sauvegarde puis relecture : le choix doit survivre
        var tag = be.saveWithFullMetadata(this.level.registryAccess());
        check("four : choix écrit dans la sauvegarde", tag.toString().contains("polytest:smelting_b"),
            tag);
        BlockEntity copy = BlockEntity.loadStatic(FURNACE, be.getBlockState(), tag,
            this.level.registryAccess());
        this.level.removeBlockEntity(FURNACE);
        this.level.setBlockEntity(copy);
      }
      case 820 -> {
        AbstractFurnaceBlockEntity be = (AbstractFurnaceBlockEntity) this.level.getBlockEntity(FURNACE);
        check("four, choix B après relecture de la sauvegarde", Items.EMERALD, be.getItem(2));
        this.crafter();
      }
      case 840 -> this.crafterDone("crafter_a");
      case 860 -> {
        this.crafterDone("crafter_b");
        this.level.setBlockAndUpdate(FURNACE, Blocks.AIR.defaultBlockState());
        this.level.setBlockAndUpdate(CRAFTER, Blocks.AIR.defaultBlockState());
        this.level.setChunkForced(0, 0, false);
        LOG.info("POLYTEST FIN ok={} echecs={}", this.ok, this.ko);
        this.ticks = -1;
      }
      default -> {
      }
    }
  }

  /** Établi, inventaire et table de forge avec un faux joueur. */
  private void players() {
    ItemStack vanilla = this.level.getServer().getRecipeManager()
        .getRecipeFor(RecipeType.CRAFTING, input(), this.level).orElseThrow().value()
        .assemble(input());
    CraftingMenu menu = new CraftingMenu(1, this.player.getInventory(),
        ContainerLevelAccess.create(this.level, BlockPos.ZERO.above(100)));
    this.player.containerMenu = menu;
    menu.getSlot(1).set(of(Items.DIRT, 10));
    menu.getSlot(2).set(of(Items.STICK, 10));
    check("établi sans choix = recette du jeu", vanilla.getItem(), menu.getSlot(0).getItem());
    var data = PolymorphApi.getInstance().getPlayerRecipeData(this.player);
    check("établi : deux résultats proposés", data.getRecipesList().size() == 2,
        data.getRecipesList());
    select("craft_b");
    check("établi, choix B", Items.EMERALD, menu.getSlot(0).getItem());
    select("craft_a");
    check("établi, choix A", Items.DIAMOND, menu.getSlot(0).getItem());
    select("craft_b");
    this.player.tickCount++;
    menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, this.player);
    check("établi : prise du résultat B", Items.EMERALD, menu.getCarried());
    check("établi : ingrédients consommés une fois", menu.getSlot(1).getItem().getCount() == 9
        && menu.getSlot(2).getItem().getCount() == 9, menu.getSlot(1).getItem());
    check("établi : choix B gardé pour la suite", Items.EMERALD, menu.getSlot(0).getItem());
    menu.setCarried(ItemStack.EMPTY);
    this.player.tickCount++;
    menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, this.player);
    int emeralds = this.player.getInventory().countItem(Items.EMERALD);
    int diamonds = this.player.getInventory().countItem(Items.DIAMOND);
    check("établi : tout fabriquer (Maj)", emeralds == 9 && diamonds == 0,
        emeralds + " émeraudes, " + diamonds + " diamants");
    check("établi : grille vidée", menu.getSlot(1).getItem().isEmpty(), menu.getSlot(1).getItem());
    check("établi vide : plus de choix proposé", data.getRecipesList().size() < 2,
        data.getRecipesList());
    this.player.getInventory().clearContent();

    var inventory = this.player.inventoryMenu;
    this.player.containerMenu = inventory;
    this.player.tickCount++;
    inventory.getSlot(1).set(of(Items.DIRT, 1));
    inventory.getSlot(2).set(of(Items.STICK, 1));
    select("craft_a");
    check("inventaire 2x2, choix A", Items.DIAMOND, inventory.getSlot(0).getItem());
    select("craft_b");
    check("inventaire 2x2, choix B", Items.EMERALD, inventory.getSlot(0).getItem());
    inventory.getSlot(1).set(ItemStack.EMPTY);
    inventory.getSlot(2).set(ItemStack.EMPTY);

    SmithingMenu smithing = new SmithingMenu(2, this.player.getInventory(),
        ContainerLevelAccess.create(this.level, BlockPos.ZERO.above(100)));
    this.player.containerMenu = smithing;
    this.player.tickCount++;
    smithing.getSlot(0).set(of(Items.STICK, 1));
    smithing.getSlot(1).set(of(Items.DIRT, 1));
    smithing.getSlot(2).set(of(Items.BONE, 1));
    select("smith_a");
    check("table de forge, choix A", Items.DIAMOND, smithing.getSlot(3).getItem());
    select("smith_b");
    check("table de forge, choix B", Items.EMERALD, smithing.getSlot(3).getItem());

    // Livre de recettes : la recette choisie dans le livre l'emporte
    CraftingMenu book = new CraftingMenu(3, this.player.getInventory(),
        ContainerLevelAccess.create(this.level, BlockPos.ZERO.above(100)));
    this.player.containerMenu = book;
    for (String path : new String[] {"craft_a", "craft_b"}) {
      this.player.getInventory().clearContent();
      this.player.getInventory().add(of(Items.DIRT, 4));
      this.player.getInventory().add(of(Items.STICK, 4));
      this.player.tickCount++;
      RecipeHolder<?> holder = ServerRecipes.byId(this.level, id(path)).orElseThrow();
      book.handlePlacement(false, false, holder, this.level, this.player.getInventory());
      check("livre de recettes, " + path, path.equals("craft_a") ? Items.DIAMOND : Items.EMERALD,
          book.getSlot(0).getItem());
      book.getSlot(1).set(ItemStack.EMPTY);
      book.getSlot(2).set(ItemStack.EMPTY);
      for (int i = 1; i < 10; i++) {
        book.getSlot(i).set(ItemStack.EMPTY);
      }
    }
    this.player.getInventory().clearContent();
    this.player.containerMenu = this.player.inventoryMenu;
  }

  private static CraftingInput input() {
    return CraftingInput.of(2, 1, List.of(of(Items.DIRT, 1), of(Items.STICK, 1)));
  }

  private void placeFurnace(String name) {
    this.level.setBlockAndUpdate(FURNACE, Blocks.FURNACE.defaultBlockState());
    this.furnace((AbstractFurnaceBlockEntity) this.level.getBlockEntity(FURNACE), null);
  }

  private void furnace(AbstractFurnaceBlockEntity be, String choice) {
    be.setItem(2, ItemStack.EMPTY);
    be.setItem(1, of(Items.COAL, 8));
    be.setItem(0, of(Items.DIRT, 1));
    if (choice != null) {
      selectBlock(be.createMenu(5, this.player.getInventory(), this.player), choice);
    }
  }

  private void crafter() {
    this.level.setBlockAndUpdate(CRAFTER, Blocks.CRAFTER.defaultBlockState()
        .setValue(BlockStateProperties.ORIENTATION, net.minecraft.core.FrontAndTop.EAST_UP));
    this.level.setBlockAndUpdate(CRAFTER.east(), Blocks.CHEST.defaultBlockState());
    this.crafterStart("craft_a");
  }

  private void crafterStart(String choice) {
    CrafterBlockEntity be = (CrafterBlockEntity) this.level.getBlockEntity(CRAFTER);
    be.setItem(0, of(Items.DIRT, 1));
    be.setItem(1, of(Items.STICK, 1));
    CrafterMenu menu = (CrafterMenu) be.createMenu(6, this.player.getInventory(), this.player);
    PolymorphApi.getInstance().getBlockEntityRecipeData(be).addListener(this.player);
    selectBlock(menu, choice);
    check("fabricateur : aperçu " + choice, choice.equals("craft_a") ? Items.DIAMOND : Items.EMERALD,
        menu.getSlot(45).getItem());
    this.level.setBlockAndUpdate(CRAFTER.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
  }

  private void crafterDone(String name) {
    var chest = (net.minecraft.world.Container) this.level.getBlockEntity(CRAFTER.east());
    check("fabricateur : " + name, name.endsWith("a") ? Items.DIAMOND : Items.EMERALD,
        chest.getItem(0));
    chest.setItem(0, ItemStack.EMPTY);
    this.level.setBlockAndUpdate(CRAFTER.above(), Blocks.AIR.defaultBlockState());
    if (name.endsWith("a")) {
      this.crafterStart("craft_b");
    } else {
      this.level.setBlockAndUpdate(CRAFTER.east(), Blocks.AIR.defaultBlockState());
    }
  }

  /** Conflits réels : on fabrique une grille valable pour chaque recette et on compte les recettes qui l'acceptent. */
  private static void conflicts(ServerLevel level) {
    var manager = level.getServer().getRecipeManager();
    Map<String, String> lines = new TreeMap<>();
    int grids = 0;
    int same = 0;
    for (RecipeHolder<CraftingRecipe> holder : manager.recipeMap().byType(RecipeType.CRAFTING)) {
      if (holder.value() instanceof CustomRecipe) {
        continue;
      }
      List<Optional<Ingredient>> list = holder.value() instanceof ShapedRecipe shaped
          ? shaped.getIngredients()
          : holder.value().placementInfo().ingredients().stream().map(Optional::of).toList();
      if (list.isEmpty()) {
        continue;
      }
      int width = holder.value() instanceof ShapedRecipe s ? s.getWidth() : Math.min(3, list.size());
      int height = (list.size() + width - 1) / width;
      int variants = list.stream().flatMap(Optional::stream).mapToInt(i -> (int) i.items().count())
          .max().orElse(1);
      for (int v = 0; v < Math.min(variants, 40); v++) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < width * height; i++) {
          Optional<Ingredient> ingredient = i < list.size() ? list.get(i) : Optional.empty();
          int n = v;
          stacks.add(ingredient.map(in -> {
            var items = in.items().toList();
            return items.isEmpty() ? ItemStack.EMPTY : new ItemStack(items.get(n % items.size()));
          }).orElse(ItemStack.EMPTY));
        }
        CraftingInput input = CraftingInput.of(width, height, stacks);
        List<RecipeHolder<CraftingRecipe>> matching;
        try {
          matching = ServerRecipes.getMatching(RecipeType.CRAFTING, input, level);
        } catch (RuntimeException e) {
          continue;
        }
        grids++;
        if (matching.size() < 2) {
          continue;
        }
        Map<String, String> outputs = new TreeMap<>();
        for (RecipeHolder<CraftingRecipe> match : matching) {
          ItemStack out = match.value().assemble(input);
          outputs.merge(out.toString(), match.id().identifier().toString(), (a, b) -> a + " + " + b);
        }
        if (outputs.size() > 1) {
          lines.putIfAbsent(outputs.toString(), stacks.toString());
        } else {
          same++;
        }
      }
    }
    List<String> out = new ArrayList<>();
    out.add("grilles essayées : " + grids + ", conflits au résultat différent : " + lines.size()
        + ", grilles à recettes doublées mais résultat identique : " + same);
    lines.forEach((k, v) -> out.add(k + "   <- " + v));
    try {
      Files.write(Path.of("logs/polytest-conflits.log"), out);
    } catch (java.io.IOException e) {
      LOG.error("écriture", e);
    }
    LOG.info("POLYTEST CONFLITS {}", out.getFirst());
  }

  /** Scène pour le vrai client : ouvre les menus l'un après l'autre et les remplit. */
  private void scene(MinecraftServer server) {
    if (server.getPlayerList().getPlayers().isEmpty()) {
      this.scene = -1;
      return;
    }
    ServerPlayer real = server.getPlayerList().getPlayers().getFirst();
    ServerLevel world = real.level();
    this.scene++;
    BlockPos pos = real.blockPosition().above(6);
    switch (this.scene) {
      case 200 -> {
        // ContainerLevelAccess.NULL ne calcule aucun resultat : il faut un vrai etabli
        world.setBlockAndUpdate(pos, Blocks.CRAFTING_TABLE.defaultBlockState());
        real.openMenu(new SimpleMenuProvider((i, inv, p) -> new CraftingMenu(i, inv,
            ContainerLevelAccess.create(world, pos)), Component.literal("Etabli")));
        real.containerMenu.getSlot(1).set(of(Items.DIRT, 10));
        real.containerMenu.getSlot(2).set(of(Items.STICK, 10));
      }
      case 500 -> {
        real.closeContainer();
        real.getInventory().clearContent();
        world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
      }
      // le client ouvre son inventaire vers 540, comme un joueur qui pose ensuite ses objets
      case 565 -> {
        real.inventoryMenu.getSlot(1).set(of(Items.DIRT, 10));
        real.inventoryMenu.getSlot(2).set(of(Items.STICK, 10));
        LOG.info("POLYTEST SCENE inventaire");
      }
      case 800 -> {
        real.inventoryMenu.getSlot(1).set(ItemStack.EMPTY);
        real.inventoryMenu.getSlot(2).set(ItemStack.EMPTY);
        world.setBlockAndUpdate(pos, Blocks.FURNACE.defaultBlockState());
        AbstractFurnaceBlockEntity be = (AbstractFurnaceBlockEntity) world.getBlockEntity(pos);
        be.setItem(1, of(Items.COAL, 8));
        be.setItem(0, of(Items.DIRT, 10));
        real.openMenu(be);
      }
      case 1200 -> {
        LOG.info("POLYTEST SCENE four : {}", ((AbstractFurnaceBlockEntity) world.getBlockEntity(pos)).getItem(2));
        real.closeContainer();
        world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        real.openMenu(new SimpleMenuProvider((i, inv, p) -> new SmithingMenu(i, inv,
            ContainerLevelAccess.NULL), Component.literal("Forge")));
        real.containerMenu.getSlot(0).set(of(Items.STICK, 1));
        real.containerMenu.getSlot(1).set(of(Items.DIRT, 1));
        real.containerMenu.getSlot(2).set(of(Items.BONE, 1));
      }
      default -> {
      }
    }
  }
}
