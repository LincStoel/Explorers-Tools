package com.worldtraveler.explorerstools.compat.viaromana;

import com.worldtraveler.explorerstools.ModLang;
import com.worldtraveler.explorerstools.util.Feedback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.rasanovum.rosetta.network.RosettaNetwork;
import net.rasanovum.viaromana.ViaRomanaConfig;
import net.rasanovum.viaromana.client.data.ChartingSession;
import net.rasanovum.viaromana.client.data.ClientGraphContext;
import net.rasanovum.viaromana.client.gui.LinkSignScreen;
import net.rasanovum.viaromana.core.LinkHandler;
import net.rasanovum.viaromana.network.packets.DestinationRequestC2S;
import net.rasanovum.viaromana.path.DestinationIcon;
import net.rasanovum.viaromana.path.DestinationLinkType;
import net.rasanovum.viaromana.path.DestinationSettings;
import net.rasanovum.viaromana.path.LinkRequest;
import net.rasanovum.viaromana.path.Node;
import net.rasanovum.viaromana.path.PathGraph;
import net.rasanovum.viaromana.path.PathNetwork;
import net.rasanovum.viaromana.util.PathUtils;
import net.rasanovum.viaromana.util.SignEditHelper;

import javax.annotation.Nullable;

/** The client side of linking a cairn to a road. Via Romana's server checks every request again, as it does for signs. */
public final class CairnLinks {

    private CairnLinks() {
    }

    /** Opens the link screen: to change the link this cairn has, or to give it one. */
    static void edit(Player player, BlockPos cairn, String trail) {
        ClientGraphContext context = ClientGraphContext.getInstance();
        ChartingSession charting = context.getCharting();
        if (!context.readyFor(player.level().dimension()) || charting.isPending()) {
            Feedback.actionBar(player, ModLang.ROAD_NOT_READY);
            return;
        }
        PathGraph roads = PathNetwork.TYPE.client();
        LinkRequest link = LinkHandler.getLinkRequest(player.level(), cairn).orElse(null);
        boolean linked = link != null;
        if (linked && !charting.isSignLinked(cairn) && !LinkHandler.canEditDestination(player, roads, link.nodePos().asLong())) {
            Feedback.actionBar(player, ModLang.ROAD_NOT_ALLOWED);
            return;
        }
        if (!linked) {
            BlockPos node = nearestFree(player, roads, charting, cairn);
            if (node == null) {
                Feedback.actionBar(player, ModLang.ROAD_NONE_NEAR);
                return;
            }
            String name = trail.isEmpty() ? Component.translatable("gui.viaromana.default_destination_name").getString() : trail;
            link = new LinkRequest(cairn, node,
                    new DestinationSettings(DestinationLinkType.DESTINATION, name, DestinationIcon.SIGNPOST, null, null));
        }
        if (!ViaRomanaConfig.no_gui_charting) {
            Minecraft.getInstance().setScreen(new LinkSignScreen(player, link, linked));
        } else if (linked) {
            SignEditHelper.submitUnlink(cairn);
        } else {
            SignEditHelper.submitLink(link);
        }
    }

    /** The nearest point without a link, on a charted road or the one being charted. */
    @Nullable
    private static BlockPos nearestFree(Player player, PathGraph roads, ChartingSession charting, BlockPos cairn) {
        double range = PathUtils.linkRange();
        BlockPos charted = roads.nearest(cairn.asLong(), range, node -> roads.getDestination(node.getPos()).isEmpty()
                && LinkHandler.canEditDestination(player, roads, node.getPos())).map(Node::getBlockPos).orElse(null);
        BlockPos fresh = charting.getNearestCommitNode(cairn, range).map(Node.NodeData::pos)
                .filter(node -> !charting.isNodeLinked(node)).orElse(null);
        if (charted == null || fresh == null) {
            return charted == null ? fresh : charted;
        }
        return cairn.distSqr(fresh) < cairn.distSqr(charted) ? fresh : charted;
    }

    static boolean isLinked(BlockPos cairn) {
        return PathNetwork.TYPE.ready() && PathNetwork.TYPE.client().getNodeBySignPos(cairn).isPresent();
    }

    /** What Via Romana does for a click on a linked sign. */
    static void travel(BlockPos cairn, boolean autoWalk) {
        RosettaNetwork.sendToServer(new DestinationRequestC2S(cairn, autoWalk));
    }
}
