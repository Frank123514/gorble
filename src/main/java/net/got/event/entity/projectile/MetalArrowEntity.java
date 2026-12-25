package net.got.event.entity.projectile;

import net.got.init.ModEntities;
import net.got.init.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/** A forged-head arrow. One entity type per metal so the client knows which texture to draw. */
public class MetalArrowEntity extends AbstractArrow {

    public MetalArrowEntity(EntityType<? extends MetalArrowEntity> type, Level level) {
        super(type, level);
    }

    public MetalArrowEntity(EntityType<? extends MetalArrowEntity> type, LivingEntity owner, Level level,
                            ItemStack ammo, @Nullable ItemStack weapon) {
        super(type, owner, level, ammo, weapon);
    }

    public MetalArrowEntity(EntityType<? extends MetalArrowEntity> type, double x, double y, double z,
                            Level level, ItemStack ammo) {
        super(type, x, y, z, level, ammo, null);
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        if (getType() == ModEntities.STEEL_ARROW.get()) return new ItemStack(ModItems.STEEL_ARROW.get());
        if (getType() == ModEntities.WEIRWOOD_ARROW.get()) return new ItemStack(ModItems.WEIRWOOD_ARROW.get());
        if (getType() == ModEntities.DRAGONGLASS_ARROW.get()) return new ItemStack(ModItems.DRAGONGLASS_ARROW.get());
        return new ItemStack(ModItems.BRONZE_ARROW.get());
    }
}
