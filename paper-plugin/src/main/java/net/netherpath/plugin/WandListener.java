package net.netherpath.plugin;

import java.util.List;
import net.netherpath.plugin.core.Spine;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** The Nether Wand: right-click block = add point, left-click block = remove last, sneak + right-click = menu. */
public final class WandListener implements Listener {
   private final NetherPathPlugin plugin;

   public WandListener(NetherPathPlugin plugin) {
      this.plugin = plugin;
   }

   public static ItemStack wand(NetherPathPlugin plugin) {
      ItemStack stack = new ItemStack(Material.BLAZE_ROD);
      ItemMeta meta = stack.getItemMeta();
      if (meta != null) {
         meta.setDisplayName("§c§lNether Path Wand");
         meta.setLore(List.of(
            "§7Right-click the ground: §fadd a path point",
            "§7Left-click a block: §fremove the last point",
            "§7Sneak + right-click: §fopen the menu",
            "§8/netherpath help for all commands"
         ));
         meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
         meta.getPersistentDataContainer().set(plugin.wandKey(), PersistentDataType.BYTE, (byte)1);
         stack.setItemMeta(meta);
      }
      return stack;
   }

   public static boolean isWand(NetherPathPlugin plugin, ItemStack stack) {
      if (stack == null || stack.getType() != Material.BLAZE_ROD || !stack.hasItemMeta()) {
         return false;
      }
      ItemMeta meta = stack.getItemMeta();
      return meta != null && Byte.valueOf((byte)1).equals(meta.getPersistentDataContainer().get(plugin.wandKey(), PersistentDataType.BYTE));
   }

   @EventHandler
   public void onInteract(PlayerInteractEvent event) {
      if (event.getHand() != EquipmentSlot.HAND) {
         return;
      }
      Player player = event.getPlayer();
      if (!isWand(this.plugin, event.getItem())) {
         return;
      }
      Action action = event.getAction();
      if (action == Action.PHYSICAL) {
         return;
      }
      event.setCancelled(true);
      if (action == Action.RIGHT_CLICK_BLOCK) {
         if (player.isSneaking()) {
            new MenuGui(this.plugin, SessionManager.key(player)).open(player);
            return;
         }
         Block clicked = event.getClickedBlock();
         if (clicked == null) {
            return;
         }
         Block anchor = clicked.getRelative(event.getBlockFace());
         int x = anchor.getX();
         int z = anchor.getZ();
         int y = clicked.getY();
         if (event.getBlockFace() == BlockFace.DOWN) {
            y = anchor.getY();
         }
         Session session = this.plugin.sessions.get(player);
         session.worldName = player.getWorld().getName();
         Spine.Point point = new Spine.Point(x + 0.5, y, z + 0.5);
         if (!session.points.isEmpty()) {
            Spine.Point last = session.points.get(session.points.size() - 1);
            if (Math.hypot(last.x() - point.x(), last.z() - point.z()) < 1.5) {
               player.sendMessage("§c[NetherPath] §fThat point is already here.");
               return;
            }
         }
         session.points.add(point);
         player.sendMessage("§c[NetherPath] §fPoint " + session.points.size() + " added at " + x + " " + y + " " + z + ". Right-click to continue; sneak + right-click for the menu.");
      } else if (action == Action.LEFT_CLICK_BLOCK) {
         this.removeLast(player);
      } else if (action == Action.RIGHT_CLICK_AIR) {
         if (player.isSneaking()) {
            new MenuGui(this.plugin, SessionManager.key(player)).open(player);
         } else {
            player.sendMessage("§c[NetherPath] §fAim at a block to add a point. Sneak + right-click opens the menu.");
         }
      }
   }

   private void removeLast(Player player) {
      Session session = this.plugin.sessions.get(player);
      if (session.points.isEmpty()) {
         player.sendMessage("§c[NetherPath] §fNo points to remove.");
         return;
      }
      session.points.remove(session.points.size() - 1);
      player.sendMessage("§c[NetherPath] §fPoint removed. Points left: " + session.points.size() + ".");
   }

   @EventHandler
   public void onDrop(PlayerDropItemEvent event) {
      if (isWand(this.plugin, event.getItemDrop().getItemStack())) {
         event.setCancelled(true);
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      Session session = this.plugin.sessions.remove(event.getPlayer());
      if (session != null) {
         this.plugin.holograms.clear(session.key);
      }
   }
}
