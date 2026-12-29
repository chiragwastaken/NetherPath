package net.netherpath;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import net.netherpath.plan.Bridge;
import net.netherpath.plan.Settings;
import net.netherpath.plan.Spine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Net {
   private static final Logger LOG = LoggerFactory.getLogger("netherpath");

   private Net() {
   }

   static void register() {
      PayloadTypeRegistry.serverboundPlay().register(Net.Build.TYPE, Net.Build.CODEC);
      PayloadTypeRegistry.serverboundPlay().register(Net.Undo.TYPE, Net.Undo.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(Net.Answer.TYPE, Net.Answer.CODEC);

      ServerPlayNetworking.registerGlobalReceiver(Net.Build.TYPE, (m, ctx) -> {
         Net.Answer a;
         try {
            a = Builder.order(ctx.player(), m.line(), m.set());
         } catch (RuntimeException e) {
            LOG.error("NetherPath could not be planned or built", e);
            a = new Net.Answer("failed", 0);
         }
         ServerPlayNetworking.send(ctx.player(), a);
      });

      ServerPlayNetworking.registerGlobalReceiver(Net.Undo.TYPE, (m, ctx) -> {
         Net.Answer a;
         try {
            a = Builder.takeBack(ctx.player());
         } catch (RuntimeException e) {
            LOG.error("NetherPath could not undo", e);
            a = new Net.Answer("failed", 0);
         }
         ServerPlayNetworking.send(ctx.player(), a);
      });
   }

   public record Answer(String kind, int blocks) implements CustomPacketPayload {
      public static final Type<Net.Answer> TYPE = new Type<>(NetherPath.id("answer"));
      public static final StreamCodec<FriendlyByteBuf, Net.Answer> CODEC = StreamCodec.of(
         (b, m) -> {
            b.writeUtf(m.kind, 16);
            b.writeVarInt(m.blocks);
         },
         b -> new Net.Answer(b.readUtf(16), b.readVarInt())
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record Build(Spine line, Settings set) implements CustomPacketPayload {
      public static final Type<Net.Build> TYPE = new Type<>(NetherPath.id("build"));
      public static final StreamCodec<FriendlyByteBuf, Net.Build> CODEC = StreamCodec.of(
         (b, m) -> {
            writeSettings(b, m.set);
            m.line.write(b);
         },
         b -> {
            Settings s = readSettings(b);
            return new Net.Build(Spine.read(b), s);
         }
      );

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   public record Undo() implements CustomPacketPayload {
      public static final Type<Net.Undo> TYPE = new Type<>(NetherPath.id("undo"));
      public static final StreamCodec<FriendlyByteBuf, Net.Undo> CODEC = StreamCodec.unit(new Net.Undo());

      @Override
      public Type<? extends CustomPacketPayload> type() {
         return TYPE;
      }
   }

   static void writeSettings(FriendlyByteBuf b, Settings s) {
      b.writeUtf(s.style(), 64);
      b.writeByte(s.width());
      b.writeByte(s.decor());
      b.writeByte(s.wild());
      b.writeByte(s.lights());
      b.writeUtf(s.bridge().id, 32);
      b.writeBoolean(s.tunnel());
      b.writeBoolean(s.join());
      b.writeLong(s.seed());
   }

   static Settings readSettings(FriendlyByteBuf b) {
      String style = b.readUtf(64);
      int width = b.readByte();
      int decor = b.readByte();
      int wild = b.readByte();
      int lights = b.readByte();
      Bridge bridge = Bridge.byId(b.readUtf(32));
      boolean tunnel = b.readBoolean();
      boolean join = b.readBoolean();
      long seed = b.readLong();
      return new Settings(style, width, decor, wild, lights, bridge, tunnel, join, seed);
   }
}
