package net.ty.createcraftedbeginning.content.opticalpower.amethystcapturecage;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.ReadOnlyScoreInfo;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.ScoreAccess;
import net.minecraft.world.scores.Scoreboard;

import javax.annotation.ParametersAreNonnullByDefault;

@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
final class AmethystCaptureScoreboard {
    private static final String COMPOUND_KEY_TEAM = "CageTeam";
    private static final String COMPOUND_KEY_SCORES = "CageScores";

    private AmethystCaptureScoreboard() {
    }

    static void save(Entity entity, CompoundTag snapshot) {
        Scoreboard board = entity.level().getScoreboard();
        PlayerTeam team = board.getPlayersTeam(entity.getScoreboardName());
        if (team != null) {
            snapshot.putString(COMPOUND_KEY_TEAM, team.getName());
        }

        RegistryAccess registries = entity.registryAccess();
        CompoundTag scores = new CompoundTag();
        for (Objective objective : board.listPlayerScores(entity).keySet()) {
            ReadOnlyScoreInfo info = board.getPlayerScoreInfo(entity, objective);
            if (info == null) {
                continue;
            }

            Score score = new Score();
            score.value(info.value());
            score.setLocked(info.isLocked());
            score.display(board.getOrCreatePlayerScore(entity, objective).display());
            score.numberFormat(info.numberFormat());
            scores.put(objective.getName(), score.write(registries));
        }
        if (scores.isEmpty()) {
            return;
        }

        snapshot.put(COMPOUND_KEY_SCORES, scores);
    }

    static void copySnapshot(CompoundTag from, CompoundTag to) {
        if (from.contains(COMPOUND_KEY_TEAM, Tag.TAG_STRING)) {
            to.putString(COMPOUND_KEY_TEAM, from.getString(COMPOUND_KEY_TEAM));
        }
        if (!from.contains(COMPOUND_KEY_SCORES, Tag.TAG_COMPOUND)) {
            return;
        }

        to.put(COMPOUND_KEY_SCORES, from.getCompound(COMPOUND_KEY_SCORES).copy());
    }

    static void restore(Entity entity, CompoundTag snapshot) {
        Scoreboard board = entity.level().getScoreboard();
        if (snapshot.contains(COMPOUND_KEY_TEAM, Tag.TAG_STRING)) {
            PlayerTeam team = board.getPlayerTeam(snapshot.getString(COMPOUND_KEY_TEAM));
            if (team != null) {
                board.addPlayerToTeam(entity.getScoreboardName(), team);
            }
        }

        RegistryAccess registries = entity.registryAccess();
        CompoundTag scores = snapshot.getCompound(COMPOUND_KEY_SCORES);
        for (String name : scores.getAllKeys()) {
            Objective objective = board.getObjective(name);
            if (objective == null) {
                continue;
            }

            Score score = Score.read(scores.getCompound(name), registries);
            ScoreAccess target = board.getOrCreatePlayerScore(entity, objective, true);
            target.set(score.value());
            target.display(score.display());
            target.numberFormatOverride(score.numberFormat());
            if (!score.isLocked()) {
                target.unlock();
                continue;
            }

            target.lock();
        }
    }
}
