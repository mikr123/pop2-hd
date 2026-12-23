package pop2.logic;

/**
 * What the effects change in the object simulation: the object table, dying, the land of houses, burning houses, the
 * papal magnets and the neutral creatures. Built by {@link ObjectSimulation#getEffectTargets()} for {@link Processes}.
 */
record EffectTargets(
    ObjectTable objects,
    Mortality mortality,
    SettlementActions settlements,
    DisasterActions disasters,
    MagnetActions magnets,
    NeutralActions neutrals) {}
