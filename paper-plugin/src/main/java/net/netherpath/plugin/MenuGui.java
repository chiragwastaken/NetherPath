package net.netherpath.plugin;

import net.netherpath.plugin.core.MathUtil;
import java.util.ArrayList;
import java.util.List;
import net.netherpath.plugin.core.Bridge;
import net.netherpath.plugin.core.Settings;
import net.netherpath.plugin.core.Style;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

/** Chest menu with the same controls as the mod's panel: styles, sliders, bridge, toggles, build/undo/clear. */
public final class MenuGui implements InventoryHolder {
   private final NetherPathPlugin plugin;
   private final String key;
   private final Inventory inventory;

   public MenuGui(NetherPathPlugin plugin, String key) {
      this.plugin = plugin;
      this.key = key;
      this.inventory = Bukkit.createInventory(this, 54, "§8Nether Path");
   }

   @Override
   public @NotNull Inventory getInventory() {
      return this.inventory;
   }

   public void open(Player player) {
      this.fill();
      player.openInventory(this.inventory);
   }

   private static ItemStack item(Material material, String name, List<String> lore) {
      ItemStack stack = new ItemStack(material);
      ItemMeta meta = stack.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(name);
         meta.setLore(lore);
         meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
         stack.setItemMeta(meta);
      }
      return stack;
   }

   private static ItemStack pane(Material material) {
      ItemStack stack = new ItemStack(material);
      ItemMeta meta = stack.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(" ");
         stack.setItemMeta(meta);
      }
      return stack;
   }

   private static String edges(int v) {
      return v < 15 ? "neat" : (v < 45 ? "rough" : (v < 75 ? "natural" : "wild"));
   }

   private static String curves(int v) {
      return v == 0 ? "straight" : (v < 35 ? "gentle" : (v < 70 ? "winding" : "very winding"));
   }

   private static String amount(int v) {
      return v == 0 ? "none" : (v < 35 ? "few" : (v < 70 ? "some" : "many"));
   }

   private static String decor(int v) {
      return v == 0 ? "none" : (v < 35 ? "a little" : (v < 70 ? "normal" : "a lot"));
   }

   private void fill() {
      Session s = this.plugin.sessions.byKey(this.key);
      if (s == null) {
         return;
      }
      ItemStack border = pane(Material.GRAY_STAINED_GLASS_PANE);
      for (int i = 0; i < 54; i++) {
         this.inventory.setItem(i, border);
      }
      int i = 0;
      for (Style style : Style.ALL.values()) {
         boolean on = style.id().equals(s.settings.style());
         List<String> lore = new ArrayList<>();
         lore.add(on ? "§aSelected" : "§7Click to use this style");
         lore.add("§7Blocks: §f" + style.blocks().size());
         lore.add("§8/netherpath blocks " + style.id());
         this.inventory.setItem(i++, item(material(style.icon()), (on ? "§a> §f" : "§f") + style.name(), lore));
      }

      this.inventory.setItem(10, item(Material.NETHER_BRICK_SLAB, "§fWidth: §e" + s.settings.width() + (s.settings.width() == 1 ? " block" : " blocks"),
         List.of("§7How wide the path is.", "§7Left-click: +1  §7Right-click: -1", "§7Shift: 5 at a time")));
      this.inventory.setItem(11, item(Material.BLAZE_POWDER, "§fCurves: §e" + curves(s.curves),
         List.of("§7How much the path swings by itself.", "§7Left-click: +1  §7Right-click: -1", "§7Shift: 5 at a time")));
      this.inventory.setItem(12, item(Material.CRIMSON_FUNGUS, "§fDecoration: §e" + decor(s.settings.decor()),
         List.of("§7Rocks, bones, ruins, fungi,", "§7magma and glowstone beside the path.", "§7Left-click: +  §7Right-click: -  §7Shift: 5")));
      this.inventory.setItem(13, item(Material.BLACKSTONE, "§fEdges: §e" + edges(s.settings.wild()),
         List.of("§7How ragged the sides of the path are.", "§7Left-click: +  §7Right-click: -  §7Shift: 5")));
      this.inventory.setItem(14, item(Material.GLOWSTONE, "§fLights: §e" + amount(s.settings.lights()),
         List.of("§7Glowstone, shroomlight and soul lanterns", "§7beside the path or on bridges.", "§7Left-click: +  §7Right-click: -  §7Shift: 5")));
      this.inventory.setItem(16, item(Material.CRYING_OBSIDIAN, "§fBridges: §e" + s.settings.bridge().label,
         List.of("§7How the path crosses lava and deep gaps.", "§7Click for the next kind; right-click for the previous.")));

      this.inventory.setItem(19, item(Material.NETHERRACK, "§fTunnel: " + (s.settings.tunnel() ? "§aon" : "§coff"),
         List.of("§7On: carves headroom and ceiling lights when", "§7the path goes through netherrack.", "§7Off: only open ground.")));
      this.inventory.setItem(21, item(Material.NETHER_BRICK_FENCE, "§fJoin paths: " + (s.settings.join() ? "§aon" : "§coff"),
         List.of("§7On: blocks already there in the same style", "§7are left alone.", "§7Off: the path is built over them.")));
      this.inventory.setItem(23, item(Material.FIRE_CHARGE, "§fShuffle",
         List.of("§7Same path, other details.")));
      this.inventory.setItem(25, item(Material.BOOK, "§fBlocks list",
         List.of("§7Every style and its blocks:", "§f/netherpath blocks", "§7List one style:", "§f/netherpath blocks <style>")));

      boolean ready = s.points.size() >= 2;
      this.inventory.setItem(38, item(Material.NETHER_STAR, ready ? "§a§lBUILD PATH" : "§7Set two points first",
         List.of("§7Puts the path into the world.", "§7You can undo it.", ready ? "§7Points: " + s.points.size() : "§7Use the wand or /netherpath add")));
      this.inventory.setItem(40, item(Material.SPECTRAL_ARROW, "§fUndo last path",
         List.of("§7Takes the last built path away again.")));
      this.inventory.setItem(42, item(Material.BARRIER, "§fClear points",
         List.of("§7Start over. Built paths stay.")));
   }

   private static Material material(String name) {
      Material m = Material.matchMaterial(name);
      return m != null ? m : Material.NETHERRACK;
   }

   public void clickSlot(int slot, boolean right, boolean shift, Player player) {
      if (slot < 0 || slot >= 54) {
         return;
      }
      Session s = this.plugin.sessions.byKey(this.key);
      if (s == null) {
         player.closeInventory();
         return;
      }
      Settings set = s.settings;
      int step = (right ? -1 : 1) * (shift ? 5 : 1);
      if (slot >= 0 && slot < 9) {
         Style[] all = Style.ALL.values().toArray(new Style[0]);
         if (slot < all.length) {
            s.settings = set.withStyle(all[slot].id());
            this.fill();
         }
         return;
      }
      switch (slot) {
         case 10 -> s.settings = set.withWidth(set.width() + step);
         case 11 -> s.curves = MathUtil.clamp(s.curves + step, 0, 100);
         case 12 -> s.settings = set.withDecor(set.decor() + step);
         case 13 -> s.settings = set.withWild(set.wild() + step);
         case 14 -> s.settings = set.withLights(set.lights() + step);
         case 16 -> s.settings = set.withBridge(Bridge.get(set.bridge().ordinal() + (right ? -1 : 1)));
         case 19 -> s.settings = set.withTunnel(!set.tunnel());
         case 21 -> s.settings = set.withJoin(!set.join());
         case 23 -> s.settings = set.withSeed(System.nanoTime());
         case 38 -> {
            String msg = this.plugin.buildManager.build(s, player.getWorld());
            player.closeInventory();
            player.sendMessage("§c[NetherPath] §f" + msg);
            return;
         }
         case 40 -> {
            player.closeInventory();
            player.sendMessage("§c[NetherPath] §f" + this.plugin.buildManager.undo(s.key, player.getWorld()));
            return;
         }
         case 42 -> {
            s.points.clear();
            player.sendMessage("§c[NetherPath] §fPoints cleared. Built paths stay.");
         }
         default -> {
            return;
         }
      }
      this.fill();
   }
}
