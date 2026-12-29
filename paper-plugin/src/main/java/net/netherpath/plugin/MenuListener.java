package net.netherpath.plugin;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/** Routes clicks inside the NetherPath chest menu to the holder; everything else stays untouched. */
public final class MenuListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      if (!(event.getView().getTopInventory().getHolder() instanceof MenuGui gui)) {
         return;
      }
      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (event.getClickedInventory() == null || !event.getClickedInventory().equals(event.getView().getTopInventory())) {
         return;
      }
      gui.clickSlot(event.getRawSlot(), event.isRightClick(), event.isShiftClick(), player);
   }

   @EventHandler
   public void onDrag(InventoryDragEvent event) {
      if (event.getView().getTopInventory().getHolder() instanceof MenuGui) {
         event.setCancelled(true);
      }
   }
}
