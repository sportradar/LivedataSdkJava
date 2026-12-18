package com.sportradar.livedata.sdk.feed.livescout.entities;

import com.sportradar.livedata.sdk.feed.common.enums.Team;
import com.sportradar.livedata.sdk.feed.common.exceptions.InvalidEntityException;
import com.sportradar.livedata.sdk.feed.livescout.enums.BallEventType;
import com.sportradar.livedata.sdk.feed.livescout.enums.TeamPlayerStatsType;
import com.sportradar.livedata.sdk.feed.livescout.enums.TeamStatsType;
import com.sportradar.livedata.sdk.proto.dto.incoming.livescout.*;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static java.util.Collections.emptyMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SuppressWarnings({"JavaDoc"})
class JaxbLiveScoutEntityFactoryHelperTest {

    @Test
    void buildMatchHeaderEntity_Null_Input_Test() {
        assertThrows(NullPointerException.class, () ->
            JaxbLiveScoutEntityFactoryHelper.buildMatchHeaderEntity(null)
        );
    }

    @Test
    void buildMatchHeaderEntity_Empty_Input_Test() throws Exception {
        MatchHeaderEntity result = JaxbLiveScoutEntityFactoryHelper.buildMatchHeaderEntity(new Match());
        assertThat(result).isEqualTo(new MatchHeaderEntity());
    }

    @Test
    void buildMatchHeaderEntity_OK_Input_Test() throws Exception {
        Match match = new Match();
        LiveScoutProtoEntityFactory.insertMatchHeaderData(match, 57);
        MatchHeaderEntity expected = LiveScoutProtoEntityFactory.buildMatchHeaderEntity(57);

        MatchHeaderEntity result = JaxbLiveScoutEntityFactoryHelper.buildMatchHeaderEntity(match);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void buildScoutEventEntity_Null_Input_Test() {
        assertThrows(NullPointerException.class, () ->
            JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(null)
        );
    }

    @Test
    void buildScoutEventEntity_Empty_Input_Test() throws Exception {
        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(new Event());
        assertThat(result).isEqualTo(new ScoutEventEntity());
    }

    @Test
    void buildScoutEventEntity_OK_Input_Test() throws Exception {
        Event input = LiveScoutProtoEntityFactory.buildEvent(27);
        ScoutEventEntity expected = LiveScoutProtoEntityFactory.buildScoutEventEntity(27);

        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void shouldParsePlayerPositions() throws InvalidEntityException {
        Event input = LiveScoutProtoEntityFactory.buildEvent(587438753);
        input.setHomeplayerpositions("123456=x:1,y:324");
        input.setAwayplayerpositions("123456=x:1,y:99;234567=x:23,y:33;345678=x:0,y:0");
        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertEquals(Map.of(123456, Pair.of(1, 324)), result.getHomePlayerPositions());
        assertEquals(Map.of(
            123456, Pair.of(1, 99),
            234567, Pair.of(23, 33),
            345678, Pair.of(0, 0)), result.getAwayPlayerPositions());
    }

    @Test
    void shouldNotParsePlayerPositions() throws InvalidEntityException {
        Event input = LiveScoutProtoEntityFactory.buildEvent(938743874);
        input.setAwayplayerpositions("");
        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertEquals(emptyMap(), result.getHomePlayerPositions());
        assertEquals(emptyMap(), result.getAwayPlayerPositions());
    }

    @Test
    void shouldMapBasketballBonusFlags() throws InvalidEntityException {
        Event input = LiveScoutProtoEntityFactory.buildEvent(1011);
        input.setBonushome((byte) 1);
        input.setBonusaway((byte) 0);
        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertThat(result.getBonusHome()).isTrue();
        assertThat(result.getBonusAway()).isFalse();
    }

    @Test
    void shouldMapBallEventTypeWhenBallEventPresent() throws InvalidEntityException {
        Event input = new Event();
        input.setBallevent(BallEventType.HIT.getValue());

        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);

        assertThat(result.getBallEventType()).isEqualTo(BallEventType.HIT);
    }

    @Nested
    class BuildScoutEventEntityInvalidEnumerations {

        @Test
        void shouldThrowInvalidEntityExceptionWhenInningHalfEmpty() {
            Event input = new Event();
            input.setInninghalf("");

            assertThatThrownBy(() -> JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input))
                    .isInstanceOf(InvalidEntityException.class)
                    .hasMessageContaining("Event.getInninghalf()");
        }

        @Test
        void shouldThrowInvalidEntityExceptionWhenServerInvalid() {
            Event input = new Event();
            input.setServer("not-a-team");

            assertThatThrownBy(() -> JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input))
                    .isInstanceOf(InvalidEntityException.class)
                    .hasMessageContaining("Event.getServer()");
        }

        @Test
        void shouldThrowInvalidEntityExceptionWhenSideInvalid() {
            Event input = new Event();
            input.setSide("not-a-team");

            assertThatThrownBy(() -> JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input))
                    .isInstanceOf(InvalidEntityException.class)
                    .hasMessageContaining("Event.getSide()");
        }

        @Test
        void shouldThrowInvalidEntityExceptionWhenStatisticsContainsInvalidSide() {
            Statistics statistics = LiveScoutProtoEntityFactory.buildScoutEventStatistics();
            statistics.getBattersstatstotal().setSide("not-a-team");
            Event input = new Event();
            input.setStatistics(statistics);

            assertThatThrownBy(() -> JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input))
                    .isInstanceOf(InvalidEntityException.class)
                    .hasMessageContaining("Event.getStatistics()");
        }
    }

    @Test
    void buildScoutEventEntity_1743_Test() throws Exception {
        Event input = LiveScoutProtoEntityFactory.buildEvent(3);
        input.setType(1743);
        input.setAwayteamstatsi5("Stats 5");
        input.setAwayteamstatstotal("Stats total");
        ScoutEventEntity expected = LiveScoutProtoEntityFactory.buildScoutEventEntity(3);
        expected.setTypeId(1743);
        TeamStatisticsEntity stats = new TeamStatisticsEntity();
        stats.setAwayTeamStatsI5("Stats 5");
        stats.setAwayTeamStatsTotal("Stats total");
        expected.setTeamStatistics(stats);

        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void buildScoutEventEntity_1714_Test() throws Exception {
        Event input = LiveScoutProtoEntityFactory.buildEvent(3);
        input.setType(1714);
        input.setAwaypitchersstatstotal("Pitcher Stats total");
        input.setHomebattersstatstotal("Batter Stats total");
        ScoutEventEntity expected = LiveScoutProtoEntityFactory.buildScoutEventEntity(3);
        expected.setTypeId(1714);
        PlayerStatisticsEntity stats = new PlayerStatisticsEntity();
        stats.setAwayPitchersStatsTotal("Pitcher Stats total");
        stats.setHomeBattersStatsTotal("Batter Stats total");
        expected.setPlayerStatistics(stats);

        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void buildScoutEventEntity_2378_Test() throws Exception {
        Event input = LiveScoutProtoEntityFactory.buildEvent(3);
        input.setType(2378);
        input.setShotmakeprobability(72);
        input.setOffensivereboundchance(28);
        ScoutEventEntity expected = LiveScoutProtoEntityFactory.buildScoutEventEntity(3);
        expected.setTypeId(2378);
        expected.setShotMakeProbability(72);
        expected.setOffensiveReboundChance(28);

        ScoutEventEntity result = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(input);
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void buildPlayerEntity_Null_Input_Test() {
        assertThrows(NullPointerException.class, () ->
            JaxbLiveScoutEntityFactoryHelper.buildPlayerEntity(null)
        );
    }

    @Test
    void buildPlayerEntity_Empty_Input_Test() throws Exception {
        PlayerEntity expected = new PlayerEntity();
        expected.setTeam(Team.NONE);//because incoming msg is using primitive, which cannot be null, only 0
        PlayerEntity result = JaxbLiveScoutEntityFactoryHelper.buildPlayerEntity(new Player());
        assertThat(result).isEqualTo(expected);
    }

    @Test
    void buildPlayerEntity_OK_Input_Test() throws Exception {
        Player input = LiveScoutProtoEntityFactory.buildPlayer(81);
        PlayerEntity expected = LiveScoutProtoEntityFactory.buildPlayerEntity(81);

        PlayerEntity result = JaxbLiveScoutEntityFactoryHelper.buildPlayerEntity(input);
        assertThat(result).isEqualTo(expected);
    }

    @Nested
    class BuildScoutEventStatistics {

        private StatisticsEntity statistics;

        @BeforeEach
        void setUp() throws Exception {
            Event event = new Event();
            event.setStatistics(LiveScoutProtoEntityFactory.buildScoutEventStatistics());
            statistics = JaxbLiveScoutEntityFactoryHelper.buildScoutEventEntity(event).getStatistics();
        }

        @Test
        void shouldMapBattersStatsWhenStatisticsPresent() {
            BattersStatsTotalEntity battersStats = statistics.getBattersStatsTotal();
            assertThat(battersStats.getSide()).isEqualTo(Team.HOME);
            assertThat(battersStats.getPlayerStats()).hasSize(2);

            PlayerStatsEntity firstBatter = battersStats.getPlayerStats().get(0);
            assertThat(firstBatter.getPid()).isEqualTo(1L);
            assertThat(firstBatter.getStats()).hasSize(2);
            assertThat(firstBatter.getStats().get(1).getName()).isEqualTo("stats2");
        }

        @Test
        void shouldMapPitchersStatsWhenStatisticsPresent() {
            PitchersStatsTotalEntity pitchersStats = statistics.getPitchersStatsTotal();
            assertThat(pitchersStats.getSide()).isEqualTo(Team.AWAY);
            assertThat(pitchersStats.getPlayerStats()).hasSize(2);
        }

        @Test
        void shouldMapTeamStatsWhenStatisticsPresent() {
            List<TeamStatsEntity> teamStats = statistics.getTeamStats();
            assertThat(teamStats)
                    .extracting(TeamStatsEntity::getSide, TeamStatsEntity::getType)
                    .containsExactly(
                            tuple(Team.HOME, TeamStatsType.TOTAL),
                            tuple(Team.AWAY, TeamStatsType.INNING5));
            assertThat(teamStats.get(0).getStats()).hasSize(2);
            assertThat(teamStats.get(0).getStats().get(1).getValue()).isEqualTo("value6");
            assertThat(teamStats.get(1).getStats()).hasSize(2);
            assertThat(teamStats.get(1).getStats().get(0).getName()).isEqualTo("stats7");
        }

        @Test
        void shouldMapTeamPlayerStatsWhenStatisticsPresent() {
            assertThat(statistics.getTeamPlayerStats()).hasSize(1);

            TeamPlayerStatsEntity teamPlayerStats = statistics.getTeamPlayerStats().get(0);
            assertThat(teamPlayerStats.getSide()).isEqualTo(Team.HOME);
            assertThat(teamPlayerStats.getType()).isEqualTo(TeamPlayerStatsType.TOTAL);
            assertThat(teamPlayerStats.getStats())
                    .extracting(PlayerStatsEntity::getPid)
                    .containsExactly(3L, 4L);
            assertThat(teamPlayerStats.getStats().get(0).getStats())
                    .extracting(StatsEntity::getName, StatsEntity::getValue)
                    .containsExactly(tuple("stats9", "value9"), tuple("stats10", "value10"));
            assertThat(teamPlayerStats.getStats().get(1).getStats())
                    .extracting(StatsEntity::getName, StatsEntity::getValue)
                    .containsExactly(tuple("stats11", "value11"), tuple("stats12", "value12"));
        }
    }
}
