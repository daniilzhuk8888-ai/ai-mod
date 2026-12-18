package com.sweetboy.registry;

import com.sweetboy.SweetBoyMod;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SweetBoyMod.MODID);

    public static final RegistryObject<Item> SWEET_BOY_SPAWN_EGG = ITEMS.register("sweet_boy_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.SWEET_BOY, 0xFFB6D9, 0xB59CFF, new Item.Properties()));
}
