package pop2.ui;

/**
 * Everything that can be shown besides the game itself: the original's screens and the requesters.
 */
record Pages(
    MainMenuPage mainMenu,
    BattlePage battle,
    DeityPage deity,
    ResultPage result,
    ProgressPage progress,
    GameRequesterPage gameRequester,
    OptionsPage options,
    FilesPage files,
    CheatsPage cheats,
    FixesPage fixes,
    HelpPage help,
    NetworkPage network,
    NetworkMessagePage networkMessage,
    DiskError diskError) {}
