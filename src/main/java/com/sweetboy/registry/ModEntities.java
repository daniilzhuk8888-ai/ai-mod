package com.sweetboy.registry;

import com.sweetboy.SweetBoyMod;
import com.sweetboy.entity.SweetBoyEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SweetBoyMod.MODID);

    public static final RegistryObject<EntityType<SweetBoyEntity>> SWEET_BOY = ENTITIES.register("sweet_boy",
            () -> EntityType.Builder.of(SweetBoyEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build("sweet_boy"));
}
