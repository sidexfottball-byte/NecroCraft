package studio.osx2.necrocraft;

import java.util.Arrays;
import java.util.Collections;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** Standalone contract checks; archive and in-world crater checks are separate. */
public final class RetiredSoulStarCheck {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static NBTTagCompound book(String id, int progress) {
        NBTTagCompound book = new NBTTagCompound();
        book.setInteger("QuestBook", 3);
        book.setInteger("Failures", 2);
        book.setInteger("Claimed", 1 << 2);
        book.setInteger("Done2", 1 << 10);
        book.setLong("QuestEnd", 12000);
        book.setInteger("QuestSpan", 5000);
        book.setInteger("QuestNotice", 1);
        book.setLong("RobberyNext", 460000);
        NBTTagCompound entry = new NBTTagCompound();
        entry.setString("Id", id);
        entry.setInteger("Progress", progress);
        NBTTagList active = new NBTTagList();
        active.appendTag(entry);
        book.setTag("Active", active);
        return book;
    }

    public static void main(String[] args) {
        RaidCommand raid = new RaidCommand();
        check(raid.getTabCompletions(null, null, new String[]{""}, null)
                .equals(Arrays.asList("start", "stop")));
        // "star" also matches the prefix of the still-supported "start" command.
        check(raid.getTabCompletions(null, null, new String[]{"star"}, null).equals(Collections.singletonList("start")));

        SystemQuests.Quest star = SystemQuests.Quest.FALLING_STAR;
        check(star.ordinal() == 3 && SystemQuests.Quest.GATE_RACE.ordinal() == 4 && !star.staged());
        NBTTagCompound abandoned = book(star.id, 0);
        SystemQuests.refresh(abandoned, 0);
        check(SystemQuests.activeCount(abandoned) == 0 && !abandoned.hasKey("QuestEnd"));
        check(abandoned.getInteger("Failures") == 2 && abandoned.getInteger("Penalty") == 0);
        check(abandoned.getInteger("Claimed") == 1 << 2 && abandoned.getInteger("Done2") == 1 << 10);
        check(abandoned.getLong("RobberyNext") == 460000);
        NBTTagCompound passOne = abandoned.copy();
        SystemQuests.refresh(abandoned, 0);
        check(abandoned.equals(passOne));

        NBTTagCompound earned = book(star.id, 1);
        NBTTagCompound earnedBefore = earned.copy();
        SystemQuests.refresh(earned, 0);
        check(earned.equals(earnedBefore) && SystemQuests.ready(earned, star));
        SystemQuests.Reward reward = SystemQuests.claim(earned, star);
        check(reward != null && reward.experience == 150 && reward.levels == 4);
        check(SystemQuests.claim(earned, star) == null);

        NBTTagCompound other = book(SystemQuests.Quest.FLAWLESS.id, 4);
        NBTTagCompound prior = other.copy();
        SystemQuests.refresh(other, 0);
        check(other.equals(prior));
        System.out.println("N18g checks PASS: command suggestions, legacy incomplete and earned contracts, unrelated progress unchanged");
    }
}
