package com.superhero.superserummod.client.debug;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

/** The last few hundred debug events and log warnings (safe from any thread) */
public final class DebugLog {

  public record Line(String time, char level, String text) {}

  private static final int MAX = 300;
  private static final Deque<Line> LINES = new ConcurrentLinkedDeque<>();

  private DebugLog() {}

  /** level: 'I' info, 'W' warning, 'E' error */
  public static void add(char level, String text) {
    LINES.addLast(
      new Line(
        LocalTime.now().truncatedTo(ChronoUnit.SECONDS).toString(),
        level,
        text
      )
    );
    while (LINES.size() > MAX) {
      LINES.pollFirst();
    }
  }

  public static List<Line> recent(int count) {
    List<Line> all = new ArrayList<>(LINES);
    return all.subList(Math.max(0, all.size() - count), all.size());
  }

  public static String text() {
    StringBuilder out = new StringBuilder();
    for (Line line : LINES) {
      out
        .append(line.time())
        .append(' ')
        .append(line.level())
        .append(' ')
        .append(line.text())
        .append('\n');
    }
    return out.toString();
  }

  public static void clear() {
    LINES.clear();
  }
}
