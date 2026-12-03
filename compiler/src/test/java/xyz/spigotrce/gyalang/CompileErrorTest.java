package xyz.spigotrce.gyalang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import xyz.spigotrce.gyalang.ast.CompileError;

/** Compilation failures must report file, line and column, not a raw offset. */
class CompileErrorTest {

  private static CompileError fail(String source) {
    return assertThrows(CompileError.class, () -> new Compiler(source, "bad.glg").compile());
  }

  @Test
  void parseErrorReportsLineColumnAndSourceLine() {
    CompileError e =
        fail(
            """
            class Main:
                def main() -> None:
                    x: int = = 5
            """);
    assertEquals(3, e.getLine());
    assertEquals(18, e.getColumn());
    String message = e.getMessage();
    assertTrue(message.startsWith("bad.glg:3:18: error: "), message);
    assertTrue(message.contains("x: int = = 5"), message);
    assertTrue(message.endsWith(" ".repeat(17) + "^"), message);
  }

  @Test
  void lexerErrorReportsLineAndColumn() {
    CompileError e =
        fail(
            """
            class Main:
                def main() -> None:
                    x: int = 1 @ 2
            """);
    assertEquals(3, e.getLine());
    assertEquals(20, e.getColumn());
    assertTrue(e.getMessage().startsWith("bad.glg:3:20: error: "), e.getMessage());
  }

  @Test
  void typeErrorReportsStatementLine() {
    CompileError e =
        fail(
            """
            class Main:
                def main() -> None:
                    a: int = 1
                    x: int = "hello"
            """);
    assertEquals(4, e.getLine());
    String message = e.getMessage();
    assertTrue(message.startsWith("bad.glg:4: error: "), message);
    assertTrue(message.contains("type mismatch"), message);
    assertTrue(message.contains("x: int = \"hello\""), message);
    assertTrue(message.endsWith(" ".repeat(8) + "^"), message);
  }

  @Test
  void methodLevelErrorPointsAtTheDefLine() {
    CompileError e =
        fail(
            """
            class Main:
                def main() -> None:
                    pass

                def main() -> None:
                    pass
            """);
    assertEquals(5, e.getLine());
    assertTrue(e.getMessage().contains("duplicate method"), e.getMessage());
  }

  @Test
  void missingEntryClassHasNoLineButNamesTheFile() {
    CompileError e =
        fail(
            """
            class Foo:
                def main() -> None:
                    pass
            """);
    assertEquals(0, e.getLine());
    assertTrue(e.getMessage().startsWith("bad.glg: error: "), e.getMessage());
  }

  @Test
  void unterminatedTripleQuotedStringPointsAtItsOpening() {
    CompileError e =
        fail(
            """
            class Main:
                def main() -> None:
                    pass

            \"\"\"
            never closed
            """);
    assertEquals(5, e.getLine());
    assertEquals(1, e.getColumn());
    assertTrue(
        e.getMessage().contains("unterminated triple-quoted string literal"), e.getMessage());
  }

  @Test
  void unterminatedSingleLineStringIsRejected() {
    CompileError e =
        fail(
            """
            class Main:
                def main() -> None:
                    print("abc)
            """);
    assertEquals(3, e.getLine());
    assertEquals(15, e.getColumn());
    assertTrue(e.getMessage().contains("unterminated string literal"), e.getMessage());
  }
}
