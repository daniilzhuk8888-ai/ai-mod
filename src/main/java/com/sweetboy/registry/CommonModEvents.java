package com.sweetboy.registry;

import com.sweetboy.SweetBoyMod;
import com.sweetboy.entity.SweetBoyEntity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SweetBoyMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class CommonModEvents {
    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.SWEET_BOY.get(), SweetBoyEntity.createAttributes().build());
    }
}
