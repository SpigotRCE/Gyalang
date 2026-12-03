package xyz.spigotrce.gyalang;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.annotation.Annotation;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Reads the generated {@code Metadata} annotation back through reflection. */
class MetadataTest {

  private static final String SOURCE =
      """
      class Counter:
          def __init__(self: Counter, start: int) -> None:
              self.value: int = start

          def add(self: Counter, amount: int = 1, *rest: int) -> int:
              return self.value + amount

      class Main:
          def main() -> None:
              c: Counter = Counter(0)
              print(c.add(2))
      """;

  private static class MapClassLoader extends ClassLoader {
    private final Map<String, byte[]> classes;

    MapClassLoader(Map<String, byte[]> classes) {
      super(MetadataTest.class.getClassLoader());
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

  private static Annotation metadataOf(Class<?> type) {
    for (Annotation annotation : type.getAnnotations()) {
      if (annotation.annotationType().getName().equals("xyz.spigotrce.gyalang.runtime.Metadata")) {
        return annotation;
      }
    }
    return null;
  }

  private static Object element(Annotation annotation, String name) throws Exception {
    return annotation.annotationType().getMethod(name).invoke(annotation);
  }

  private static Class<?> load(String className) throws Exception {
    Map<String, byte[]> classes = new Compiler(SOURCE, "meta.glg").compile();
    return new MapClassLoader(classes).loadClass(className);
  }

  @Test
  void regularClassCarriesMetadata() throws Exception {
    Annotation meta = metadataOf(load("gyalang.generated.Counter"));
    assertNotNull(meta);
    assertEquals(1, element(meta, "k"));
    assertArrayEquals(new int[] {1, 0, 0}, (int[]) element(meta, "mv"));
    assertEquals("meta.glg", element(meta, "src"));
    assertArrayEquals(new String[] {"value:int"}, (String[]) element(meta, "fields"));
    assertArrayEquals(
        new String[] {
          "__init__(self:Counter,start:int)->None",
          "add(self:Counter,amount:int=default,*rest:int)->int"
        },
        (String[]) element(meta, "methods"));
  }

  @Test
  void entryClassIsMarkedAndStaticMethodsAreFlagged() throws Exception {
    Annotation meta = metadataOf(load("gyalang.generated.Main"));
    assertNotNull(meta);
    assertEquals(2, element(meta, "k"));
    assertArrayEquals(new String[] {}, (String[]) element(meta, "fields"));
    assertArrayEquals(new String[] {"static main()->None"}, (String[]) element(meta, "methods"));
  }
}
