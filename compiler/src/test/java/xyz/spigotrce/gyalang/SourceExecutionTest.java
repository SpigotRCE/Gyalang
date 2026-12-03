package xyz.spigotrce.gyalang;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Compiles real Gyalang source (as it would be written in a .glg file) through the full lexer ->
 * parser -> codegen pipeline, then runs the output with the real JVM.
 */
class SourceExecutionTest {

  @TempDir Path tempDir;

  @Test
  void simplePrintAndMath() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                x: int = 5
                y: int = 3
                print(x)
                print(x + y)
        """;
    assertEquals("5\n8", executeSource(source, "basic.glg"));
  }

  @Test
  void intsAreArbitraryPrecision() throws Exception {
    String source =
        """
        class Main:
            def factorial(n: int) -> int:
                if n <= 1:
                    return 1
                return n * Main.factorial(n - 1)

            def main() -> None:
                print(Main.factorial(25))
                print(2147483647 + 1)
                print(-2147483648 - 1)
                big: int = 99999999999999999999999999
                print(big * big)
                print(big == big, big < big + 1)
        """;
    assertEquals(
        "15511210043330985984000000\n"
            + "2147483648\n"
            + "-2147483649\n"
            + "9999999999999999999999999800000000000000000000000001\n"
            + "True True",
        executeSource(source, "bigint.glg"));
  }

  @Test
  void floorDivisionAndModuloFloorLikePython() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                a: int = -7
                b: int = 2
                print(a // b, a % b)
                print(b // a, b % a)
                print(-7 // 2, -7 % 2, 7 // -2, 7 % -2)
        """;
    assertEquals("-4 1\n-1 -5\n-4 1 -4 -1", executeSource(source, "floor.glg"));
  }

  @Test
  void trueDivisionYieldsFloatLikePython() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                a: int = -7
                b: int = 2
                print(a / b, 7 / -2, 10 / 5)
                print(10 / 3 * 3 + 10 % 3)
                print(10000000000000000000000000.0 / 7.0, 10000000.0, 0.0001, 0.00001)
        """;
    assertEquals(
        "-3.5 -3.5 2.0\n11.0\n1.4285714285714288e+24 10000000.0 0.0001 1e-05",
        executeSource(source, "truediv.glg"));
  }

  @Test
  void intFieldsStartAtZero() throws Exception {
    String source =
        """
        class Counter:
            def __init__(self: Counter) -> None:
                self.n: int

        class Main:
            def main() -> None:
                c: Counter = Counter()
                c.n = c.n + 1
                print(c.n)
        """;
    assertEquals("1", executeSource(source, "fielddefault.glg"));
  }

  private String executeSource(String source, String filename) throws Exception {
    Compiler compiler = new Compiler(source, filename);
    Map<String, byte[]> classes = compiler.compile();

    Path out = tempDir.resolve("classes");
    for (Map.Entry<String, byte[]> entry : classes.entrySet()) {
      Path classFile = out.resolve(entry.getKey() + ".class");
      Files.createDirectories(classFile.getParent());
      Files.write(classFile, entry.getValue());
    }

    String javaHome = System.getProperty("java.home");
    String className = "gyalang.generated.Main";

    Process process =
        new ProcessBuilder(javaHome + "/bin/java", "-cp", out.toString(), className)
            .redirectErrorStream(true)
            .start();

    String output;
    try (InputStream is = process.getInputStream();
         ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
      byte[] buf = new byte[4096];
      int n;
      while ((n = is.read(buf)) != -1) {
        bos.write(buf, 0, n);
      }
      output = bos.toString();
    }

    int exitCode = process.waitFor();
    assertEquals(0, exitCode, "JVM exited with " + exitCode + ":\n" + output);
    return output.replace("\r\n", "\n").trim();
  }

  @Test
  void ifElse() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                x: int = 5
                if x > 3:
                    print("big")
                else:
                    print("small")
        """;
    assertEquals("big", executeSource(source, "branch.glg"));
  }

  @Test
  void whileLoop() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                i: int = 0
                while i < 3:
                    print(i)
                    i = i + 1
        """;
    assertEquals(
        """
        0
        1
        2""",
        executeSource(source, "loop.glg"));
  }

  @Test
  void forLoopOverString() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                out: str = ""
                ch: str
                for ch in "abc":
                    out = out + ch
                print(out)
                count: int = 0
                for ch in "hello":
                    count = count + 1
                print(count)
        """;
    assertEquals("abc\n5", executeSource(source, "for.glg"));
  }

  @Test
  void rangeLoop() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                total: int = 0
                i: int
                for i in range(4):
                    total = total + i
                print(total)
                for i in range(2, 5):
                    print(i)
                for i in range(3, 0, -1):
                    print(i)
        """;
    assertEquals(
        """
        6
        2
        3
        4
        3
        2
        1""",
        executeSource(source, "range.glg"));
  }

  @Test
  void mathBuiltins() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                print(abs(-5))
                print(abs(-2.5))
                print(min(3, 7))
                print(max(3, 7))
                print(round(3.6))
                print(sqrt(16.0))
        """;
    assertEquals(
        """
        5
        2.5
        3
        7
        4
        4.0""",
        executeSource(source, "math.glg"));
  }

  @Test
  void stringBuiltins() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                print(sum(range(1, 5)))
                print(ord("A"))
                print(chr(66))
                print(len("hello"))
        """;
    assertEquals(
        """
        10
        65
        B
        5""",
        executeSource(source, "stringbuiltins.glg"));
  }

  @Test
  void printWithSepAndEnd() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                print("Hello", "World")
                print("a", "b", "c", sep=", ")
                print("x", end="")
                print("|")
        """;
    assertEquals(
        """
        Hello World
        a, b, c
        x|""",
        executeSource(source, "printkw.glg"));
  }

  @Test
  void printAcceptsFileAndFlushKeywords() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                print("a", "b", sep="-", file="io", flush=True)
                print("c", flush=False)
                print("d", end="")
        """;
    assertEquals(
        """
        a-b
        c
        d""",
        executeSource(source, "printfull.glg"));
  }

  @Test
  void methodDefaultsAndKeywords() throws Exception {
    String source =
        """
        class Main:
            def greet(name: str, greeting: str = "Hello", punct: str = "!") -> None:
                print(greeting, name, sep=" ", end="")
                print(punct)

            def main() -> None:
                Main.greet("Alice")
                Main.greet("Bob", "Hi")
                Main.greet("Carol", greeting="Hey", punct=".")
                Main.greet("Dave", punct="?", greeting="Yo")
        """;
    assertEquals(
        """
        Hello Alice!
        Hi Bob!
        Hey Carol.
        Yo Dave?""",
        executeSource(source, "defaults.glg"));
  }

  @Test
  void constructorWithMethodDefaults() throws Exception {
    String source =
        """
        class Point:
            def __init__(self: Point, x: int = 0, y: int = 0) -> None:
                self.x: int = x
                self.y: int = y
            def show(self: Point) -> None:
                print(self.x, self.y, sep=",")

        class Main:
            def main() -> None:
                Point().show()
                Point(3).show()
                Point(3, 4).show()
                Point(y=7).show()
        """;
    assertEquals(
        """
        0,0
        3,0
        3,4
        0,7""",
        executeSource(source, "ctor_defaults.glg"));
  }

  @Test
  void methodVarargs() throws Exception {
    String source =
        """
        class Main:
            def show(label: str, *nums: int) -> None:
                print(label, end=":")
                n: int
                for n in nums:
                    print(" ", n, sep="", end="")
                print()

            def main() -> None:
                Main.show("none")
                Main.show("one", 5)
                Main.show("three", 1, 2, 3)
        """;
    assertEquals(
        """
        none:
        one: 5
        three: 1 2 3""",
        executeSource(source, "varargs.glg"));
  }

  @Test
  void instanceMethodWithTypedParams() throws Exception {
    String source =
        """
        class Math:
            def add(self: Math, a: int, b: int) -> int:
                return a + b

        class Main:
            def main() -> None:
                print(Math().add(40, 2))
        """;
    assertEquals("42", executeSource(source, "method.glg"));
  }

  @Test
  void staticMethodCall() throws Exception {
    String source =
        """
        class Util:
            def double(n: int) -> int:
                return n * 2

        class Main:
            def main() -> None:
                print(Util.double(21))
        """;
    assertEquals("42", executeSource(source, "static.glg"));
  }

  @Test
  void constructorWithFieldsAndMethods() throws Exception {
    String source =
        """
        class Counter:
            def __init__(self: Counter, start: int) -> None:
                self.count: int = start

            def bump(self: Counter) -> None:
                self.count = self.count + 1

            def get(self: Counter) -> int:
                return self.count

        class Main:
            def main() -> None:
                c: Counter = Counter(10)
                c.bump()
                c.bump()
                print(c.get())
        """;
    assertEquals("12", executeSource(source, "counter.glg"));
  }

  @Test
  void twoObjectsHaveIndependentFields() throws Exception {
    String source =
        """
        class Counter:
            def __init__(self: Counter, start: int) -> None:
                self.count: int = start

            def bump(self: Counter) -> None:
                self.count = self.count + 1

            def get(self: Counter) -> int:
                return self.count

        class Main:
            def main() -> None:
                a: Counter = Counter(0)
                b: Counter = Counter(100)
                a.bump()
                print(a.get())
                print(b.get())
        """;
    assertEquals("1\n100", executeSource(source, "independent.glg"));
  }

  @Test
  void builtinLenAndStr() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                s: str = "hello"
                print(len(s))
                print(str(100))
        """;
    assertEquals("5\n100", executeSource(source, "builtins.glg"));
  }

  @Test
  void typedVariables() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                a: int = 10
                b: float = a
                print(a)
                print(b)
        """;
    assertEquals("10\n10.0", executeSource(source, "typed.glg"));
  }

  @Test
  void typedVariableWithoutInitializerDefaultsToZero() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                count: int
                print(count)
        """;
    assertEquals("0", executeSource(source, "typed_default.glg"));
  }

  @Test
  void mixedIntFloatArithmeticProducesFloat() throws Exception {
    String source =
        """
        class Main:
            def main() -> None:
                x: float = 2 + 3.5
                print(x)
        """;
    assertEquals("5.5", executeSource(source, "mixed.glg"));
  }

  @Test
  void floatFieldStorageWorks() throws Exception {
    String source =
        """
        class Bank:
            def __init__(self: Bank) -> None:
                self.balance: float = 0.0

            def deposit(self: Bank, amount: float) -> None:
                self.balance = self.balance + amount

            def get_balance(self: Bank) -> float:
                return self.balance

        class Main:
            def main() -> None:
                b: Bank = Bank()
                b.deposit(1.5)
                b.deposit(2.25)
                print(b.get_balance())
        """;
    assertEquals("3.75", executeSource(source, "bank.glg"));
  }

  @Test
  void mismatchedAssignmentIsRejected() {
    String source =
        """
        class Main:
            def main() -> None:
                a: int = 1
                a = "oops"
        """;
    assertThrows(IllegalStateException.class, () -> new Compiler(source, "bad.glg").compile());
  }

  @Test
  void readBeforeDeclarationIsRejected() {
    String source =
        """
        class Main:
            def main() -> None:
                print(x)
                x = 1
        """;
    assertThrows(IllegalStateException.class, () -> new Compiler(source, "undef.glg").compile());
  }

  @Test
  void missingEntryClassIsRejected() {
    String source =
        """
        class Foo:
            def main() -> None:
                print(1)
        """;
    assertThrows(IllegalStateException.class, () -> new Compiler(source, "nomain.glg").compile());
  }

  @Test
  void entryClassWithoutMainIsRejected() {
    String source =
        """
        class Main:
            def helper(self: Main) -> None:
                print(1)
        """;
    assertThrows(IllegalStateException.class, () -> new Compiler(source, "nomethod.glg").compile());
  }
}
