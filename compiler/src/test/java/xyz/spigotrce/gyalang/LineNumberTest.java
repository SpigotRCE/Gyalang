package xyz.spigotrce.gyalang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Checks that stack traces of compiled code point at the real source lines. */
class LineNumberTest {

  // Line numbers matter: they are asserted below.
  private static final String SOURCE =
      """
      class Boom:
          def __init__(self: Boom) -> None:
              pass

          def fail(self: Boom) -> None:
              pass
              x: int = int("oops")

      class Main:
          def main() -> None:
              b: Boom = Boom()
              n: int = 0
              while n < 3:
                  n = n + 1
              b.fail()
      """;

  private static class MapClassLoader extends ClassLoader {
    private final Map<String, byte[]> classes;

    MapClassLoader(Map<String, byte[]> classes) {
      super(LineNumberTest.class.getClassLoader());
      this.classes = classes;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
      byte[] bytes = classes.get(name.replace('.', '/'));
      if (bytes == null) {
        throw new ClassNotFoundException(name);
      }
      return defineClass(name, bytes, 0, bytes.length);
    }
  }

  private static StackTraceElement frame(Throwable error, String className, String method) {
    for (StackTraceElement element : error.getStackTrace()) {
      if (element.getClassName().equals(className) && element.getMethodName().equals(method)) {
        return element;
      }
    }
    return null;
  }

  @Test
  void stackTraceUsesSourceFileAndLines() throws Exception {
    Map<String, byte[]> classes = new Compiler(SOURCE, "lines.glg").compile();
    Class<?> main = new MapClassLoader(classes).loadClass("gyalang.generated.Main");
    Method entry = main.getMethod("main", String[].class);

    Throwable error =
        org.junit.jupiter.api.Assertions.assertThrows(
                InvocationTargetException.class, () -> entry.invoke(null, (Object) new String[0]))
            .getCause();

    StackTraceElement inFail = frame(error, "gyalang.generated.Boom", "fail");
    assertNotNull(inFail);
    assertEquals("lines.glg", inFail.getFileName());
    assertEquals(7, inFail.getLineNumber());

    StackTraceElement inMain = frame(error, "gyalang.generated.Main", "main");
    assertNotNull(inMain);
    assertEquals("lines.glg", inMain.getFileName());
    assertEquals(15, inMain.getLineNumber());
  }
}
