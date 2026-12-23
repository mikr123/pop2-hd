package pop2.tools;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import pop2.gfx.Picture;
import pop2.logic.Command;
import pop2.logic.Game;
import pop2.logic.Game.CommandDebugLogEntry;
import pop2.logic.GameState;
import pop2.logic.ObjectCounts;
import pop2.logic.ScenarioEvent;
import pop2.logic.StrategyEntry;
import pop2.ui.App;
import pop2.ui.ScreenMode;
import pop2.ui.ScriptCommands;

/**
 * The headless run: --script "COMMAND; COMMAND; ..." works the program without a window and prints what happened.
 * Commands:
 *
 * <ul>
 *   <li>shot FILE (the game's canvas or the screen shown), loshot FILE (the canvas), hishot FILE (the 640 x 400 screen)
 *   <li>raise X Y, lower X Y, view X Y, click MX MY [BUTTON] (window points), cast EFFECT X Y [DIR], tick [N], play
 *       [N], stats, save [FILE], result, finish LOSER, mode
 *   <li>god, code CODE, spend ELEMENT, part N [STEP], godsave [FILE], godload [FILE], deityshot FILE
 *   <li>ui X Y (a click on a screen, 640 x 400), type TEXT ("_" = space), clear, enter, layout original|dev, options,
 *       specialcode CODE, pstep [N], soundlog
 *   <li>level N (settings, scenario list and strategy lists of a conquest level), next (the next level), ai (what the
 *       computer deity did)
 * </ul>
 */
public final class Script {

  /**
   * Shown where a list is empty or there is no result yet.
   */
  private static final String NOTHING = "none";

  /**
   * How many ticks "play" waits at most for the end of the level.
   */
  private static final int LONGEST_GAME = 100000;

  /**
   * How many of the latest commands "stats" and "ai" show.
   */
  private static final int SHOWN_COMMANDS = 3;

  /**
   * The deity played by the computer.
   */
  private static final int COMPUTER_DEITY = 2;

  private final App app;
  private final Path gameDir;

  private Script(App app, Path gameDir) {
    this.app = app;
    this.gameDir = gameDir;
  }

  public static void run(App app, Path gameDir, String text) throws IOException {
    final Script script = new Script(app, gameDir);
    for (final String command : text.split(";")) {
      if (!command.isBlank()) {
        script.execute(command.trim());
      }
    }
  }

  private void execute(String command) throws IOException {
    final String[] parts = command.split("\\s+");
    switch (parts[0]) {
      case "shot" -> saveShown(parts[1]);
      case "loshot" -> saveCanvas(parts[1]);
      case "hishot" -> saveScreen(parts[1]);
      case "raise", "lower" ->
          print(getCommands().changeLand(getNumber(parts, 1), getNumber(parts, 2), parts[0].equals("raise")));
      case "view" -> getCommands().moveViewTo(getNumber(parts, 1), getNumber(parts, 2));
      case "save" -> print("saved " + getCommands().save(parts.length > 1 ? parts[1] : null));
      case "tick" -> runTicks(getNumber(parts, 1, 1));
      case "play" -> playToEnd(getNumber(parts, 1, LONGEST_GAME));
      case "cast" ->
          print(getCommands().cast(parts[1], getNumber(parts, 2), getNumber(parts, 3), getNumber(parts, 4, 0)));
      case "stats" -> printStatistics();
      case "level" -> printLevel(getNumber(parts, 1));
      case "next" -> print(app.nextLevel());
      case "ai" -> printComputerCommands();
      case "result" -> printResult();
      case "finish" -> finish(getNumber(parts, 1));
      case "mode" -> print(describeMode() + " level " + app.getLevelText());
      case "god" -> printDeity();
      case "code" -> print((getCommands().getDeity().enterCode(parts[1]) ? "accepted " : "refused ") + describeDeity());
      case "spend" -> spendPoint(getNumber(parts, 1));
      case "part" -> changePart(getNumber(parts, 1), getNumber(parts, 2, 1));
      case "godsave" -> saveDeity(getDeityFile(parts));
      case "godload" ->
          print((getCommands().getDeity().load(getDeityFile(parts)) ? "loaded " : "refused ") + describeDeity());
      case "deityshot" -> saveDeityScreen(parts[1]);
      case "ui" -> clickScreen(getNumber(parts, 1), getNumber(parts, 2));
      case "type" -> type(command.substring(parts[0].length()).trim().replace('_', ' '));
      case "clear" -> getCommands().clearField();
      case "enter" -> pressEnter();
      case "layout" -> app.setDeveloperView(!parts[1].equals("original"));
      case "options" -> app.openOptions();
      case "specialcode" -> enterSpecialCode(parts[1].toUpperCase(Locale.ROOT));
      case "pstep" -> stepProgress(getNumber(parts, 1, 1));
      case "soundlog" -> print("sound: " + app.getSoundEvents());
      case "click" -> clickWindow(getNumber(parts, 1), getNumber(parts, 2), getNumber(parts, 3, 1));
      default -> print("unknown command " + parts[0] + " (level, next, ai: not here)");
    }
  }

  private static int getNumber(String[] parts, int index) {
    return Integer.parseInt(parts[index]);
  }

  private static int getNumber(String[] parts, int index, int fallback) {
    return parts.length > index ? getNumber(parts, index) : fallback;
  }

  private static void print(Object line) {
    System.out.println(line);
  }

  private ScriptCommands getCommands() {
    return app.getScriptCommands();
  }

  private String describeMode() {
    return "mode: " + app.getMode().name().toLowerCase(Locale.ROOT);
  }

  // -- pictures ------------------------------------------------------------------------------------------------------

  /**
   * The game's canvas, or the screen shown instead of it.
   */
  private void saveShown(String file) throws IOException {
    app.draw();
    save(app.getBase() != null ? app.getBase() : app.getOverlay(), file);
  }

  private void saveCanvas(String file) throws IOException {
    app.draw();
    save(app.getBase(), file);
  }

  private void saveScreen(String file) throws IOException {
    app.draw();
    save(app.getOverlay(), file);
  }

  private void saveDeityScreen(String file) throws IOException {
    final ScreenMode back = app.getMode();
    app.openDeity(back);
    saveScreen(file);
    app.showMode(back);
  }

  private static void save(Picture picture, String file) throws IOException {
    if (picture == null) {
      print("(nothing to save)");
      return;
    }
    final BufferedImage image =
        new BufferedImage(picture.getInnerWidth(), picture.getInnerHeight(), BufferedImage.TYPE_INT_ARGB);
    image.setRGB(
        0, 0, picture.getInnerWidth(), picture.getInnerHeight(), picture.getPixels(), 0, picture.getInnerWidth());
    ImageIO.write(image, "png", new File(file));
  }

  // -- the game ------------------------------------------------------------------------------------------------------

  private void runTicks(int count) {
    for (int tick = 0; tick < count; tick++) {
      app.step();
    }
    print(getCommands().getMessage());
  }

  private void playToEnd(int longest) {
    for (int tick = 0; tick < longest && app.getGame().getResult() == null; tick++) {
      app.step();
    }
    print(describeMode() + " " + getCommands().getMessage());
  }

  private void clickWindow(int x, int y, int button) {
    app.pressed(x, y, button);
    app.released(button);
    print(getCommands().getMessage());
  }

  private void finish(int loser) {
    app.finish(loser);
    printResult();
  }

  private void printResult() {
    print(formatResult(app.getGame().getResult()));
  }

  private void printStatistics() {
    final Game game = app.getGame();
    final ObjectCounts counts = game.getObjectCounts();
    System.out.printf(
        "houses %d, walkers %d, other objects %d, effects %d, mana %d : %d, last commands: %s, unhandled: %s, %s%n",
        counts.houses(),
        counts.walkers(),
        counts.others(),
        counts.effects(),
        counts.mana1(),
        counts.mana2(),
        formatLatest(game.getCommandDebugLog()),
        formatCounts(game.getObjectSimulation().getUnhandledDebugCounts()),
        formatCounts(game.getUnhandledProcessDebugCounts()));
  }

  /**
   * What the computer deity did so far.
   */
  private void printComputerCommands() {
    final List<CommandDebugLogEntry> commands =
        app.getGame().getCommandDebugLog().stream().filter(entry -> entry.owner() == COMPUTER_DEITY).toList();
    final Map<Object, Integer> counted = new LinkedHashMap<>();
    for (final CommandDebugLogEntry entry : commands) {
      counted.merge(entry.name(), 1, Integer::sum);
    }
    print(
        "computer deity: "
            + commands.size()
            + " commands "
            + formatCounts(counted)
            + " last: "
            + formatLatest(commands));
  }

  /**
   * Settings, scenario list and strategy lists of a conquest level.
   */
  private void printLevel(int level) throws IOException {
    final byte[] levels = Files.readAllBytes(gameDir.resolve("DATA").resolve("CONQUEST.DAT"));
    final List<List<StrategyEntry>> lists = app.getGame().loadLevelLists(levels, level);
    final List<String> scenario = new ArrayList<>();
    for (final ScenarioEvent event : app.getGame().getScenarioEntries()) {
      scenario.add(formatEvent(event));
    }
    print("level " + level + " scenario: " + joinOrNothing(scenario));
    for (int deity = 1; deity <= lists.size(); deity++) {
      final List<String> strategy =
          lists.get(deity - 1).stream().map(entry -> "command " + entry.command() + " aim " + entry.aim()).toList();
      print("strategy of deity " + deity + ": " + joinOrNothing(strategy));
    }
  }

  private static String formatEvent(ScenarioEvent event) {
    final Command effect = Command.of(event.getCommandCode());
    final String name = effect.isEffect() ? effect.getLogName() : "command " + event.getCommandCode();
    return "tick " + event.getTick() + " " + name + " at " + event.getX() + " " + event.getY();
  }

  // -- the deity -----------------------------------------------------------------------------------------------------

  private String describeDeity() {
    return getCommands().getDeity().describe();
  }

  private void printDeity() {
    print(describeDeity());
  }

  private void spendPoint(int element) {
    getCommands().getDeity().spendPoint(element);
    printDeity();
  }

  private void changePart(int part, int step) {
    getCommands().getDeity().cyclePart(part, step);
    printDeity();
  }

  private void saveDeity(Path file) throws IOException {
    getCommands().getDeity().save(file, "");
    print("deity saved to " + file);
  }

  /**
   * The file given, or PROTO.GOD.
   */
  private Path getDeityFile(String[] parts) {
    return parts.length > 1 ? Path.of(parts[1]) : gameDir.resolve("POPSAVE").resolve("PROTO.GOD");
  }

  // -- the screens ---------------------------------------------------------------------------------------------------

  private void clickScreen(int x, int y) {
    app.draw();
    final boolean goOn = app.pressed(x, y, 1);
    print(describeMode() + " " + (goOn ? "" : "-> quit") + " " + app.getNote());
  }

  private void type(String text) {
    for (final char character : text.toCharArray()) {
      app.type("", String.valueOf(character));
    }
  }

  private void pressEnter() {
    app.type("ENTER", "");
    print(app.getNote() + " " + describeDeity());
  }

  private void enterSpecialCode(String code) {
    getCommands().enterSpecialCode(code);
    final GameState gameState = app.getGame().getGameState();
    System.out.printf(
        "%s options 0x%x game kind %d%n",
        app.getNote(), gameState.getSpecialCodes().getBits(), gameState.getLevel().getKind().getCode());
  }

  private void stepProgress(int count) {
    for (int step = 0; step < count; step++) {
      getCommands().stepProgress();
    }
    final String progress = getCommands().describeProgress();
    print(progress != null ? progress : "progress: none");
  }

  // -- how things are printed ----------------------------------------------------------------------------------------

  /**
   * The result of a level in one line, "none" while it goes on.
   */
  private static String formatResult(Game.Result result) {
    if (result == null) {
      return NOTHING;
    }
    final String[] names = {"largest population", "highest mana", "battles won", "leader died", "effects cast"};
    final StringBuilder text = new StringBuilder();
    text.append("winner ").append(result.winner()).append(", loser ").append(result.loser());
    text.append(", human won: ").append(toYesNo(result.humanWon()));
    text.append(", days ").append(result.days()).append(", score ").append(result.score());
    for (int index = 0; index < names.length; index++) {
      final var values = result.statistics()[index];
      text.append(", ").append(names[index]).append(' ').append(values[0]).append(" : ").append(values[1]);
    }
    if (result.nextLevel() != null) {
      text.append(", next level ").append(result.nextLevel());
    }
    return text.toString();
  }

  private static String toYesNo(boolean value) {
    return value ? "yes" : "no";
  }

  /**
   * Names with their counts: "name count, name count", or "none".
   */
  private static String formatCounts(Map<Object, Integer> counts) {
    return counts.isEmpty()
        ? NOTHING
        : counts.entrySet().stream()
            .map(entry -> entry.getKey() + " " + entry.getValue())
            .collect(Collectors.joining(", "));
  }

  /**
   * The entries of the command log, separated by ";", or "none".
   */
  private static String formatLog(List<CommandDebugLogEntry> entries) {
    return entries.isEmpty() ? NOTHING : entries.stream().map(Script::formatLogEntry).collect(Collectors.joining("; "));
  }

  private static String formatLogEntry(CommandDebugLogEntry entry) {
    return String.format(
        "tick %d deity %d %s at %d %d %s paid %d",
        entry.tick(), entry.owner(), entry.name(), entry.x(), entry.y(), entry.ok() ? "done" : "refused", entry.paid());
  }

  /**
   * The latest entries of a command log.
   */
  private static String formatLatest(List<CommandDebugLogEntry> log) {
    return formatLog(log.subList(Math.max(0, log.size() - SHOWN_COMMANDS), log.size()));
  }

  private static String joinOrNothing(List<String> entries) {
    return entries.isEmpty() ? NOTHING : String.join("; ", entries);
  }
}
