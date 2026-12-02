package com.voidvvv.kz_auto_chess_n.render.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Rectangle;
import com.voidvvv.kz_auto_chess_n.config.JsonLoader;
import com.voidvvv.kz_auto_chess_n.data.GameData;
import com.voidvvv.kz_auto_chess_n.data.StatKey;
import com.voidvvv.kz_auto_chess_n.data.UnitData;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CharacterReferenceTest {
    private final GameData data = JsonLoader.loadFromDirectory(new FileHandle("../assets/data"));

    @Test void allTemplatesExposeAbilitiesAndElevenStarScaledStats() {
        assertThat(data.getUnits()).hasSize(33);
        for (UnitData unit : data.getUnits().values()) {
            for (int star = 1; star <= (unit.isBoss() ? 1 : 3); star++) {
                assertThat(CharacterSheet.compact(data.getSkill(unit.getSkillId()), star)).isNotBlank();
                List<String> full = CharacterSheet.full(unit, data.getSkill(unit.getSkillId()), star);
                assertThat(full).anyMatch(line -> line.contains("能量")).anyMatch(line -> line.contains("范围"));
                assertThat(CharacterSheet.STATS).containsExactlyInAnyOrder(StatKey.values());
            }
        }
        UnitData orc = data.getUnit("unit_warrior_01");
        assertThat(CharacterSheet.stat(CharacterSheet.baseline(orc, 2), 0, true)).isEqualTo("180 点");
        assertThat(CharacterSheet.stat(CharacterSheet.baseline(orc, 2), 1, true)).isEqualTo("27 点");
    }

    @Test void highestTierOnlyAndPreviewTierStates() {
        assertThat(TraitReference.state(4, 2, 4)).isEqualTo(TraitReference.TierState.REPLACED);
        assertThat(TraitReference.state(4, 4, 4)).isEqualTo(TraitReference.TierState.ACTIVE);
        assertThat(TraitReference.state(4, 6, 4)).isEqualTo(TraitReference.TierState.MISSING);
        assertThat(TraitReference.state(1, 2, 0)).isEqualTo(TraitReference.TierState.MISSING);
        assertThat(TraitReference.state(-1, 6, 0)).isEqualTo(TraitReference.TierState.STANDARD);
    }

    @Test void cjkWrapKeepsPunctuationAndAValueWithItsUnit() {
        assertThat(ReferenceWidgets.wrap("攻击力，持续6秒。", 4, ch -> 1))
                .isEqualTo("攻击力，\n持续\n6秒。");
        assertThat(ReferenceWidgets.wrap("对目标造成6格/秒的伤害", 8, ch -> 1))
                .isEqualTo("对目标造成\n6格/秒的伤害");
    }

    @Test void compactRibbonCanTouchTheAlreadyInsetSafeEdge() {
        Rectangle safe = new Rectangle(8, 8, 624, 344);
        Rectangle bottomDock = new Rectangle(20, 8, CharacterCard.COMPACT_WIDTH, CharacterCard.RIBBON_HEIGHT);
        assertThat(ReferenceViewport.fits(safe, bottomDock)).isTrue();
        assertThat(ReferenceViewport.fits(new Rectangle(8, 9, 624, 343), bottomDock)).isFalse();
    }

    @Test void normalAndFixtureFramesAndIconsAreTransparentPng() throws Exception {
        for (int i = 1; i <= 5; i++) assertImage("frame_cost_" + i, 36);
        assertImage("frame_boss", 36);
        assertImage("star", 12);
        for (String icon : CharacterSheet.ICONS) assertImage("stat_" + icon, 16);
    }

    private void assertImage(String name, int dimension) throws Exception {
        Path file = Paths.get("../assets/art/generated_v2/ui/ui_character_" + name + ".png");
        java.awt.image.BufferedImage image = ImageIO.read(file.toFile());
        assertThat(image.getWidth()).isEqualTo(dimension);
        assertThat(image.getHeight()).isEqualTo(dimension);
        assertThat(image.getColorModel().hasAlpha()).isTrue();
        assertThat(image.getRGB(0, 0) >>> 24).isZero();
    }
}
