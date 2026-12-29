package com.worldtraveler.explorerstools.advancement;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Things a player does with this mod that no vanilla advancement trigger can see. */
public enum Milestone implements StringRepresentable {
    SURFACE_WARP("surface_warp"),
    AFK("afk"),
    TRADER_SETTLED("trader_settled"),
    EVOKER_GLOW("evoker_glow"),
    SADDLEBAG_CHEST("saddlebag_chest"),
    TRAMPLED("trampled"),
    SADDLE_LANDING("saddle_landing"),
    VOID_RESCUE("void_rescue"),
    SPELL_RESISTED("spell_resisted"),
    RETURNED("returned"),
    TRAIL_LINKED("trail_linked"),
    UPDRAFT("updraft"),
    PICKETED("picketed"),
    PICKET_ON_FENCE("picket_on_fence");

    public static final Codec<Milestone> CODEC = StringRepresentable.fromEnum(Milestone::values);

    private final String id;

    Milestone(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
