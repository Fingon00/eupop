package ootie.service.emoji;

public enum MiscEmojis implements OotieEmoji {
    ducats,
    monarch_power,
    administrative_power,
    diplomatic_power,
    military_power,
    town,
    vassal,
    alliance,
    active_ally,
    royal_marriage,
    disputed_succession,
    influence,
    claim,
    core,
    colonist,
    cardinal,
    cube,
    prestige,
    stability,
    manpower,
    trade_power,
    trade_node,
    imperial_authority,
    not_hre,
    ill_health,
    interest,
    dnpr,
    revolutionary,
    protestant,
    battleground_area,
    rebel_unit,
    rebel_town,
    unrest,
    bot_power,
    admin_action_card,
    diplo_action_card,
    mil_action_card,
    reaction,
    battle_action,
    display_card,
    covert_action,
    prestige_1,
    prestige_2,
    prestige_3;

    @Override
    public String toString() {
        return emojiString();
    }
}
