package net.netherpath.plugin.core;

public record Pos(int x, int y, int z) {
   public Pos above() {
      return new Pos(this.x, this.y + 1, this.z);
   }

   public Pos below() {
      return new Pos(this.x, this.y - 1, this.z);
   }

   public Pos north() {
      return new Pos(this.x, this.y, this.z - 1);
   }

   public Pos south() {
      return new Pos(this.x, this.y, this.z + 1);
   }

   public Pos west() {
      return new Pos(this.x - 1, this.y, this.z);
   }

   public Pos east() {
      return new Pos(this.x + 1, this.y, this.z);
   }
}
