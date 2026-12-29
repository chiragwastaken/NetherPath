package net.netherpath;

import java.util.function.BooleanSupplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NetherPath implements ModInitializer {
   public static final String ID = "netherpath";
   public static final Logger LOG = LoggerFactory.getLogger(ID);
   public static Item wand;
   public static BooleanSupplier known = () -> true;

   public static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath(ID, path);
   }

   @Override
   public void onInitialize() {
      wand = Registry.register(
         BuiltInRegistries.ITEM,
         id("nether_wand"),
         new Item(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
            @Override
            public boolean isFoil(ItemStack stack) {
               return true;
            }

            @Override
            public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
               // Keep right-clicks for path points instead of using the air.
               return InteractionResultHolder.success(player.getItemInHand(hand));
            }

            @Override
            public InteractionResult useOn(UseOnContext context) {
               // Keep right-clicks for path points instead of opening doors or chests.
               return InteractionResult.SUCCESS;
            }
         }
      );

      ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
         if (known.getAsBoolean()) {
            output.accept(wand);
         }
      });

      PathCommands.register();
      Net.register();
      ServerLifecycleEvents.SERVER_STOPPED.register(server -> Builder.forget());
      ServerLifecycleEvents.SERVER_STOPPING.register(server -> Builder.finish());
      ServerTickEvents.END_SERVER_TICK.register(server -> Builder.tick());
      LOG.info("NetherPath loaded with {} styles", net.netherpath.plan.Style.ALL.size());
   }
}
