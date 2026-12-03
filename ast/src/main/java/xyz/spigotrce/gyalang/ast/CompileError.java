package xyz.spigotrce.gyalang.ast;

/**
 * A compilation failure with a source location.
 *
 * <p>Extends {@link IllegalStateException} so existing callers that catch it keep working. The
 * message is rendered like a compiler diagnostic once the file name and source are attached (see
 * {@link #withSource}):
 *
 * <pre>
 * code.glg:12:9: error: type mismatch for 'x': declared int but assigned str
 *    12 |         x: int = "a"
 *       |         ^
 * </pre>
 *
 * A column of {@code 0} means "unknown"; the caret then points at the first non-blank character
 * of the line. A line of {@code 0} means the location is unknown.
 */
public class CompileError extends IllegalStateException {
  private final String detail;
  private final int line;
  private final int column;
  private final String filename;
  private final String sourceLine;

  public CompileError(String detail, int line, int column) {
    this(detail, line, column, null, null);
  }

  private CompileError(String detail, int line, int column, String filename, String sourceLine) {
    super(format(detail, line, column, filename, sourceLine));
    this.detail = detail;
    this.line = line;
    this.column = column;
    this.filename = filename;
    this.sourceLine = sourceLine;
  }

  /** Builds an error for a character offset into {@code source} (1-based line and column). */
  public static CompileError atOffset(String detail, String source, int offset) {
    int clamped = Math.max(0, Math.min(offset, source.length()));
    int line = 1;
    int lineStart = 0;
    for (int i = 0; i < clamped; i++) {
      if (source.charAt(i) == '\n') {
        line++;
        lineStart = i + 1;
      }
    }
    return new CompileError(detail, line, clamped - lineStart + 1);
  }

  /** Returns a copy that knows the file name and the text of the offending line. */
  public CompileError withSource(String filename, String source) {
    if (this.filename != null) {
      return this;
    }
    String text = line > 0 ? lineText(source, line) : null;
    CompileError copy = new CompileError(detail, line, column, filename, text);
    copy.setStackTrace(getStackTrace());
    return copy;
  }

  public String getDetail() {
    return detail;
  }

  public int getLine() {
    return line;
  }

  public int getColumn() {
    return column;
  }

  public String getFilename() {
    return filename;
  }

  private static String lineText(String source, int line) {
    int current = 1;
    int start = 0;
    while (current < line) {
      int newline = source.indexOf('\n', start);
      if (newline < 0) {
        return null;
      }
      start = newline + 1;
      current++;
    }
    int end = source.indexOf('\n', start);
    String text = end < 0 ? source.substring(start) : source.substring(start, end);
    return text.endsWith("\r") ? text.substring(0, text.length() - 1) : text;
  }

  private static String format(
      String detail, int line, int column, String filename, String sourceLine) {
    StringBuilder sb = new StringBuilder();
    if (filename != null) {
      sb.append(filename);
      if (line > 0) {
        sb.append(':').append(line);
        if (column > 0) {
          sb.append(':').append(column);
        }
      }
      sb.append(": error: ").append(detail);
    } else if (line > 0) {
      sb.append("error at line ").append(line);
      if (column > 0) {
        sb.append(", column ").append(column);
      }
      sb.append(": ").append(detail);
    } else {
      sb.append("error: ").append(detail);
    }
    if (sourceLine != null && line > 0) {
      String number = Integer.toString(line);
      String gutter = " ".repeat(number.length());
      int caret = column > 0 ? column - 1 : firstNonBlank(sourceLine);
      StringBuilder pad = new StringBuilder();
      for (int i = 0; i < caret; i++) {
        pad.append(i < sourceLine.length() && sourceLine.charAt(i) == '\t' ? '\t' : ' ');
      }
      sb.append("\n  ").append(number).append(" | ").append(sourceLine);
      sb.append("\n  ").append(gutter).append(" | ").append(pad).append('^');
    }
    return sb.toString();
  }

  private static int firstNonBlank(String text) {
    for (int i = 0; i < text.length(); i++) {
      if (!Character.isWhitespace(text.charAt(i))) {
        return i;
      }
    }
    return 0;
  }
}
