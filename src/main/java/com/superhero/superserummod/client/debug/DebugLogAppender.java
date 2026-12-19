package com.superhero.superserummod.client.debug;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** Feeds WARN and ERROR lines from every mod's log into the debug menu */
public final class DebugLogAppender extends AbstractAppender {
  private DebugLogAppender() {
    super("SuperSerumDebug", null, null, true, Property.EMPTY_ARRAY);
  }

  @Override
  public void append(LogEvent event) {
    String logger = event.getLoggerName();
    String source = logger.substring(logger.lastIndexOf('.') + 1);
    String text =
      "[" + source + "] " + event.getMessage().getFormattedMessage();
    if (event.getThrown() != null) {
      text += " | " + event.getThrown();
    }
    DebugLog.add(
      event.getLevel().isMoreSpecificThan(Level.ERROR) ? 'E' : 'W',
      text
    );
  }

  /** Call once from client setup */
  public static void install() {
    LoggerContext context = (LoggerContext) LogManager.getContext(false);
    DebugLogAppender appender = new DebugLogAppender();
    appender.start();
    context
      .getConfiguration()
      .getRootLogger()
      .addAppender(appender, Level.WARN, null);
    context.updateLoggers();
  }
}
