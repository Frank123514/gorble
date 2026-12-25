package net.got.item;

import net.got.event.entity.projectile.MetalArrowEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.function.Supplier;

public class MetalArrowItem extends ArrowItem {

    private final Supplier<EntityType<MetalArrowEntity>> type;
    private final double damage;

    public MetalArrowItem(Properties props, Supplier<EntityType<MetalArrowEntity>> type, double damage) {
        super(props);
        this.type = type;
        this.damage = damage;
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, @Nullable ItemStack weapon) {
        MetalArrowEntity arrow = new MetalArrowEntity(type.get(), shooter, level, ammo.copyWithCount(1), weapon);
        arrow.setBaseDamage(damage);
        return arrow;
    }

    @Override
    public Projectile asProjectile(Level level, Position pos, ItemStack stack, Direction direction) {
        MetalArrowEntity arrow = new MetalArrowEntity(type.get(), pos.x(), pos.y(), pos.z(), level,
                stack.copyWithCount(1));
        arrow.setBaseDamage(damage);
        arrow.pickup = AbstractArrow.Pickup.ALLOWED;
        return arrow;
    }
}
