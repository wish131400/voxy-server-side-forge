package dev.xantha.vss.client.prediction;

import com.google.gson.JsonObject;
import dev.xantha.vss.common.VSSLogger;
import java.lang.reflect.Constructor;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Replays the world-generation variant of Better End Island's pillars, before the dragon fight. */
final class PredictionBetterEndIsland {
    private static final String MOD = "betterendisland";
    private static final String PACKAGE = "com.yungnickyoung.minecraft.betterendisland.world.";
    private static final BlockPos PIVOT = new BlockPos(9, 0, 9);

    private PredictionBetterEndIsland() { }

    static boolean available(JsonObject templates) {
        return templates != null && templates.has(MOD + ":pillar_initial_1") && Api.INSTANCE != null;
    }

    static void place(PredictionDecorationLevel level, RandomSource random, SpikeFeature.EndSpike spike) {
        int x = spike.getCenterX(), z = spike.getCenterZ();
        int variant = Math.min(9, (spike.getHeight() - 73) / 3);
        if (variant < 1) return;
        var manager = level.templateManager();
        var top = manager.get(new ResourceLocation(MOD, "pillar_initial_" + variant));
        var bottom = manager.get(new ResourceLocation(MOD, "pillar_bottom_" + variant));
        if (top.isEmpty() || bottom.isEmpty()) return;

        random.nextFloat(); // Same template-choice draw as the mod, even for initial pillars.
        var rotation = Rotation.getRandom(RandomSource.create(level.getSeed() ^ x ^ z));
        // Its spike layout uses the 42-block ring on the rebuilt island, 54 on the old island.
        var anchor = new BlockPos(x, (long)x * x + (long)z * z < 48L * 48 ? 70 : 60, z);
        placeTemplate(level, random, top.get(), anchor, rotation);
        placeTemplate(level, random, bottom.get(), anchor.below(67), rotation);
    }

    private static void placeTemplate(PredictionDecorationLevel level, RandomSource random, StructureTemplate template,
                                      BlockPos anchor, Rotation rotation) {
        var size = template.getSize();
        var start = anchor.offset(-size.getX() / 2, 0, -size.getZ() / 2);
        var settings = new StructurePlaceSettings().setRotation(rotation).setRotationPivot(PIVOT).setIgnoreEntities(true);
        Api.INSTANCE.processors().forEach(settings::addProcessor);
        try {
            settings.addProcessor(Api.INSTANCE.obsidian().newInstance(0));
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Better End Island pillar processor unavailable", failure);
        }
        template.placeInWorld(level, start, anchor, settings, random, 2);
    }

    private record Api(List<StructureProcessor> processors, Constructor<? extends StructureProcessor> obsidian) {
        private static final Api INSTANCE = load();

        private static Api load() {
            if (!net.minecraftforge.fml.ModList.get().isLoaded(MOD)) return null;
            try {
                var field = Class.forName(PACKAGE + "feature.BetterSpikeFeature").getDeclaredField("PROCESSORS");
                field.setAccessible(true);
                var processors = ((List<?>) field.get(null)).stream().map(StructureProcessor.class::cast).toList();
                var obsidian = Class.forName(PACKAGE + "processor.ObsidianProcessor")
                        .asSubclass(StructureProcessor.class).getConstructor(int.class);
                return new Api(processors, obsidian);
            } catch (ReflectiveOperationException | LinkageError failure) {
                VSSLogger.warn("Better End Island pillar adapter unavailable", failure);
                return null;
            }
        }
    }
}
