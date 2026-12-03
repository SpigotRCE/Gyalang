package xyz.spigotrce.gyalang;

import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Generates the runtime class that provides the built-in functions available to Gyalang programs
 * (print, input, len, int, float, str, bool).
 *
 * <p>The produced class contains one static method per built-in. Compiled Gyalang programs invoke
 * these methods directly. Frames are computed by ASM's {@code COMPUTE_FRAMES}.
 */
class RuntimeBuiltins {
  static final String CLASS_INTERNAL = "xyz/spigotrce/gyalang/runtime/Builtins";
  private static final String BIG = "java/math/BigInteger";
  private static final String BIG_DESC = "L" + BIG + ";";

  private RuntimeBuiltins() {}

  static byte[] generate() {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
    cw.visit(
        Opcodes.V1_8,
        Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_SUPER,
        CLASS_INTERNAL,
        null,
        "java/lang/Object",
        null);

    emitStringify(cw);
    emitToBig(cw);
    emitFloorDiv(cw);
    emitTrueDiv(cw);
    emitFloatRepr(cw);
    emitFloorMod(cw);
    emitPrint(cw);
    emitInput(cw);
    emitLen(cw);
    emitInt(cw);
    emitFloat(cw);
    emitStr(cw);
    emitBool(cw);
    emitAbs(cw);
    emitMin(cw);
    emitMax(cw);
    emitRound(cw);
    emitSqrt(cw);
    emitRange(cw);
    emitSum(cw);
    emitOrd(cw);
    emitChr(cw);

    cw.visitEnd();
    return cw.toByteArray();
  }

  private static void emitStringify(ClassWriter cw) {
    // String stringify(Object v) {
    //   if (v == null) return "None";
    //   if (v instanceof Boolean) return ((Boolean) v).booleanValue() ? "True" : "False";
    //   return String.valueOf(v);
    // }
    // Matches Python's text for None and booleans.
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "stringify",
            "(Ljava/lang/Object;)Ljava/lang/String;",
            null,
            null);
    mv.visitCode();
    Label notNull = new Label();
    Label notBool = new Label();
    Label isFalse = new Label();

    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitJumpInsn(Opcodes.IFNONNULL, notNull);
    mv.visitLdcInsn("None");
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notNull);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/Boolean");
    mv.visitJumpInsn(Opcodes.IFEQ, notBool);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Boolean");
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "booleanValue", "()Z", false);
    mv.visitJumpInsn(Opcodes.IFEQ, isFalse);
    mv.visitLdcInsn("True");
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitLabel(isFalse);
    mv.visitLdcInsn("False");
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notBool);
    Label notDouble = new Label();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/Double");
    mv.visitJumpInsn(Opcodes.IFEQ, notDouble);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Double");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Double", "doubleValue", "()D", false);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, CLASS_INTERNAL, "floatRepr", "(D)Ljava/lang/String;", false);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notDouble);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "java/lang/String",
        "valueOf",
        "(Ljava/lang/Object;)Ljava/lang/String;",
        false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitPrint(ClassWriter cw) {
    // Object print(Object[] objects, String sep, String end, Object file, boolean flush)
    //   System.out.print(stringify(args, sep)); System.out.print(end); return null;
    // file/flush are accepted for Python signature compatibility and ignored
    // (Gyalang always writes to stdout).
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "print",
            "([Ljava/lang/Object;Ljava/lang/String;Ljava/lang/String;Ljava/lang/Object;Z)Ljava/lang/Object;",
            null,
            null);
    mv.visitCode();

    // StringBuilder sb = new StringBuilder();
    mv.visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder");
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false);
    mv.visitVarInsn(Opcodes.ASTORE, 5); // sb

    // for (int i = 0; i < args.length; i++)
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitVarInsn(Opcodes.ISTORE, 6); // i
    Label loop = new Label();
    Label endFor = new Label();
    mv.visitLabel(loop);
    mv.visitVarInsn(Opcodes.ILOAD, 6);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ARRAYLENGTH);
    mv.visitJumpInsn(Opcodes.IF_ICMPGE, endFor);

    // if (i > 0) sb.append(sep);
    Label notFirst = new Label();
    mv.visitVarInsn(Opcodes.ILOAD, 6);
    mv.visitJumpInsn(Opcodes.IFLE, notFirst);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL,
        "java/lang/StringBuilder",
        "append",
        "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
        false);
    mv.visitInsn(Opcodes.POP);
    mv.visitLabel(notFirst);

    // sb.append(stringify(args[i]));
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitVarInsn(Opcodes.ILOAD, 6);
    mv.visitInsn(Opcodes.AALOAD);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        CLASS_INTERNAL,
        "stringify",
        "(Ljava/lang/Object;)Ljava/lang/String;",
        false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL,
        "java/lang/StringBuilder",
        "append",
        "(Ljava/lang/String;)Ljava/lang/StringBuilder;",
        false);
    mv.visitInsn(Opcodes.POP);

    // i++
    mv.visitVarInsn(Opcodes.ILOAD, 6);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.IADD);
    mv.visitVarInsn(Opcodes.ISTORE, 6);
    mv.visitJumpInsn(Opcodes.GOTO, loop);
    mv.visitLabel(endFor);

    // System.out.print(sb.toString()); System.out.print(end);
    mv.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL,
        "java/lang/StringBuilder",
        "toString",
        "()Ljava/lang/String;",
        false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/io/PrintStream", "print", "(Ljava/lang/String;)V", false);
    mv.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/io/PrintStream", "print", "(Ljava/lang/String;)V", false);

    mv.visitInsn(Opcodes.ACONST_NULL);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitInput(ClassWriter cw) {
    // String input() throws IOException, BufferedReader.readLine()
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "input",
            "(Ljava/lang/String;)Ljava/lang/String;",
            null,
            new String[] {"java/io/IOException"});
    mv.visitCode();

    // prompt: if non-null, print it first
    Label noPrompt = new Label();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitJumpInsn(Opcodes.IFNULL, noPrompt);
    mv.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;");
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/io/PrintStream", "print", "(Ljava/lang/String;)V", false);
    mv.visitLabel(noPrompt);

    // new BufferedReader(new InputStreamReader(System.in))
    mv.visitTypeInsn(Opcodes.NEW, "java/io/BufferedReader");
    mv.visitInsn(Opcodes.DUP);
    mv.visitTypeInsn(Opcodes.NEW, "java/io/InputStreamReader");
    mv.visitInsn(Opcodes.DUP);
    mv.visitFieldInsn(Opcodes.GETSTATIC, "java/lang/System", "in", "Ljava/io/InputStream;");
    mv.visitMethodInsn(
        Opcodes.INVOKESPECIAL,
        "java/io/InputStreamReader",
        "<init>",
        "(Ljava/io/InputStream;)V",
        false);
    mv.visitMethodInsn(
        Opcodes.INVOKESPECIAL, "java/io/BufferedReader", "<init>", "(Ljava/io/Reader;)V", false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/io/BufferedReader", "readLine", "()Ljava/lang/String;", false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitLen(ClassWriter cw) {
    // int len(String s) { return s.length(); }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "len", "(Ljava/lang/String;)I", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/String", "length", "()I", false);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitInt(ClassWriter cw) {
    // BigInteger int(Object v) {
    //   if (v instanceof BigInteger) return (BigInteger) v;
    //   if (v instanceof Double) return new BigDecimal(((Double) v).doubleValue()).toBigInteger();
    //   if (v instanceof Boolean) return toBig(v);
    //   return new BigInteger(String.valueOf(v).trim());
    // }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "int",
            "(Ljava/lang/Object;)" + BIG_DESC,
            null,
            null);
    mv.visitCode();
    Label notBig = new Label();
    Label notDouble = new Label();
    Label notBool = new Label();

    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, BIG);
    mv.visitJumpInsn(Opcodes.IFEQ, notBig);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, BIG);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notBig);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/Double");
    mv.visitJumpInsn(Opcodes.IFEQ, notDouble);
    mv.visitTypeInsn(Opcodes.NEW, "java/math/BigDecimal");
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Double");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Double", "doubleValue", "()D", false);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/math/BigDecimal", "<init>", "(D)V", false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/math/BigDecimal", "toBigInteger", "()" + BIG_DESC, false);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notDouble);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/Boolean");
    mv.visitJumpInsn(Opcodes.IFEQ, notBool);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC, CLASS_INTERNAL, "toBig", "(Ljava/lang/Object;)" + BIG_DESC, false);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notBool);
    mv.visitTypeInsn(Opcodes.NEW, BIG);
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "java/lang/String",
        "valueOf",
        "(Ljava/lang/Object;)Ljava/lang/String;",
        false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/lang/String", "trim", "()Ljava/lang/String;", false);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, BIG, "<init>", "(Ljava/lang/String;)V", false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitToBig(ClassWriter cw) {
    // BigInteger toBig(Object v): coerces an untyped value to an int.
    //   if (v instanceof BigInteger) return (BigInteger) v;
    //   if (v instanceof Boolean) return ((Boolean) v) ? ONE : ZERO;
    //   return BigInteger.valueOf(((Number) v).longValue());
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "toBig",
            "(Ljava/lang/Object;)" + BIG_DESC,
            null,
            null);
    mv.visitCode();
    Label notBig = new Label();
    Label notBool = new Label();
    Label isFalse = new Label();

    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, BIG);
    mv.visitJumpInsn(Opcodes.IFEQ, notBig);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, BIG);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notBig);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.INSTANCEOF, "java/lang/Boolean");
    mv.visitJumpInsn(Opcodes.IFEQ, notBool);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Boolean");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Boolean", "booleanValue", "()Z", false);
    mv.visitJumpInsn(Opcodes.IFEQ, isFalse);
    mv.visitFieldInsn(Opcodes.GETSTATIC, BIG, "ONE", BIG_DESC);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitLabel(isFalse);
    mv.visitFieldInsn(Opcodes.GETSTATIC, BIG, "ZERO", BIG_DESC);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(notBool);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitTypeInsn(Opcodes.CHECKCAST, "java/lang/Number");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Number", "longValue", "()J", false);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, BIG, "valueOf", "(J)" + BIG_DESC, false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitFloorDiv(ClassWriter cw) {
    // BigInteger floordiv(BigInteger a, BigInteger b): Python-style floor division.
    //   BigInteger[] qr = a.divideAndRemainder(b);
    //   BigInteger q = qr[0], r = qr[1];
    //   if (r.signum() != 0 && r.signum() != b.signum()) q = q.subtract(ONE);
    //   return q;
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "floordiv",
            "(" + BIG_DESC + BIG_DESC + ")" + BIG_DESC,
            null,
            null);
    mv.visitCode();
    Label done = new Label();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL,
        BIG,
        "divideAndRemainder",
        "(" + BIG_DESC + ")[" + BIG_DESC,
        false);
    mv.visitVarInsn(Opcodes.ASTORE, 2); // qr
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitInsn(Opcodes.AALOAD);
    mv.visitVarInsn(Opcodes.ASTORE, 3); // q
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.AALOAD);
    mv.visitVarInsn(Opcodes.ASTORE, 4); // r

    mv.visitVarInsn(Opcodes.ALOAD, 4);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BIG, "signum", "()I", false);
    mv.visitJumpInsn(Opcodes.IFEQ, done);
    mv.visitVarInsn(Opcodes.ALOAD, 4);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BIG, "signum", "()I", false);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BIG, "signum", "()I", false);
    mv.visitJumpInsn(Opcodes.IF_ICMPEQ, done);
    mv.visitVarInsn(Opcodes.ALOAD, 3);
    mv.visitFieldInsn(Opcodes.GETSTATIC, BIG, "ONE", BIG_DESC);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, BIG, "subtract", "(" + BIG_DESC + ")" + BIG_DESC, false);
    mv.visitVarInsn(Opcodes.ASTORE, 3);

    mv.visitLabel(done);
    mv.visitVarInsn(Opcodes.ALOAD, 3);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitTrueDiv(ClassWriter cw) {
    // double truediv(BigInteger a, BigInteger b): Python "/" on ints.
    //   return new BigDecimal(a).divide(new BigDecimal(b), MathContext.DECIMAL128).doubleValue();
    String bd = "java/math/BigDecimal";
    String bdDesc = "L" + bd + ";";
    String mc = "java/math/MathContext";
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "truediv",
            "(" + BIG_DESC + BIG_DESC + ")D",
            null,
            null);
    mv.visitCode();
    mv.visitTypeInsn(Opcodes.NEW, bd);
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, bd, "<init>", "(" + BIG_DESC + ")V", false);
    mv.visitTypeInsn(Opcodes.NEW, bd);
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, bd, "<init>", "(" + BIG_DESC + ")V", false);
    mv.visitFieldInsn(Opcodes.GETSTATIC, mc, "DECIMAL128", "L" + mc + ";");
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, bd, "divide", "(" + bdDesc + "L" + mc + ";)" + bdDesc, false);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, bd, "doubleValue", "()D", false);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitFloatRepr(ClassWriter cw) {
    // String floatRepr(double d): Python's repr(float).
    //   String s = Double.toString(d);
    //   int i = s.indexOf('E');
    //   if (i < 0) return s;                       // Java already prints it like Python
    //   int x = Integer.parseInt(s.substring(i + 1));
    //   if (x >= -4 && x < 16) {                   // Python still uses fixed notation here
    //     String p = new BigDecimal(s).stripTrailingZeros().toPlainString();
    //     return p.indexOf('.') < 0 ? p + ".0" : p;
    //   }
    //   String m = s.substring(0, i);
    //   if (m.endsWith(".0")) m = m.substring(0, m.length() - 2);
    //   int ax = Math.abs(x);
    //   return m + "e" + (x < 0 ? "-" : "+") + (ax < 10 ? "0" : "") + ax;
    String str = "java/lang/String";
    String sb = "java/lang/StringBuilder";
    String sbDesc = "L" + sb + ";";
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "floatRepr",
            "(D)Ljava/lang/String;",
            null,
            null);
    mv.visitCode();
    // locals: 0-1 = d, 2 = s, 3 = i, 4 = x, 5 = p/m, 6 = ax
    Label hasExp = new Label();
    Label sci = new Label();
    Label hasDot = new Label();
    Label noZeroSuffix = new Label();
    Label positive = new Label();
    Label noPad = new Label();

    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC, "java/lang/Double", "toString", "(D)Ljava/lang/String;", false);
    mv.visitVarInsn(Opcodes.ASTORE, 2);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitIntInsn(Opcodes.BIPUSH, 'E');
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "indexOf", "(I)I", false);
    mv.visitVarInsn(Opcodes.ISTORE, 3);
    mv.visitVarInsn(Opcodes.ILOAD, 3);
    mv.visitJumpInsn(Opcodes.IFGE, hasExp);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitLabel(hasExp);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitVarInsn(Opcodes.ILOAD, 3);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.IADD);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "substring", "(I)Ljava/lang/String;", false);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "parseInt", "(Ljava/lang/String;)I", false);
    mv.visitVarInsn(Opcodes.ISTORE, 4);

    // if (x < -4 || x >= 16) goto sci
    mv.visitVarInsn(Opcodes.ILOAD, 4);
    mv.visitIntInsn(Opcodes.BIPUSH, -4);
    mv.visitJumpInsn(Opcodes.IF_ICMPLT, sci);
    mv.visitVarInsn(Opcodes.ILOAD, 4);
    mv.visitIntInsn(Opcodes.BIPUSH, 16);
    mv.visitJumpInsn(Opcodes.IF_ICMPGE, sci);

    // fixed notation
    mv.visitTypeInsn(Opcodes.NEW, "java/math/BigDecimal");
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/math/BigDecimal", "<init>", "(Ljava/lang/String;)V", false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL,
        "java/math/BigDecimal",
        "stripTrailingZeros",
        "()Ljava/math/BigDecimal;",
        false);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/math/BigDecimal", "toPlainString", "()Ljava/lang/String;", false);
    mv.visitVarInsn(Opcodes.ASTORE, 5);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitIntInsn(Opcodes.BIPUSH, '.');
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "indexOf", "(I)I", false);
    mv.visitJumpInsn(Opcodes.IFGE, hasDot);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitLdcInsn(".0");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "concat", "(Ljava/lang/String;)Ljava/lang/String;", false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitLabel(hasDot);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitInsn(Opcodes.ARETURN);

    // scientific notation
    mv.visitLabel(sci);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitVarInsn(Opcodes.ILOAD, 3);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "substring", "(II)Ljava/lang/String;", false);
    mv.visitVarInsn(Opcodes.ASTORE, 5);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitLdcInsn(".0");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "endsWith", "(Ljava/lang/String;)Z", false);
    mv.visitJumpInsn(Opcodes.IFEQ, noZeroSuffix);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "length", "()I", false);
    mv.visitInsn(Opcodes.ICONST_2);
    mv.visitInsn(Opcodes.ISUB);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, str, "substring", "(II)Ljava/lang/String;", false);
    mv.visitVarInsn(Opcodes.ASTORE, 5);
    mv.visitLabel(noZeroSuffix);

    mv.visitVarInsn(Opcodes.ILOAD, 4);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "abs", "(I)I", false);
    mv.visitVarInsn(Opcodes.ISTORE, 6);

    mv.visitTypeInsn(Opcodes.NEW, sb);
    mv.visitInsn(Opcodes.DUP);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, sb, "<init>", "()V", false);
    mv.visitVarInsn(Opcodes.ALOAD, 5);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, sb, "append", "(Ljava/lang/String;)" + sbDesc, false);
    mv.visitLdcInsn("e");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, sb, "append", "(Ljava/lang/String;)" + sbDesc, false);
    mv.visitVarInsn(Opcodes.ILOAD, 4);
    mv.visitJumpInsn(Opcodes.IFGE, positive);
    mv.visitLdcInsn("-");
    Label signDone = new Label();
    mv.visitJumpInsn(Opcodes.GOTO, signDone);
    mv.visitLabel(positive);
    mv.visitLdcInsn("+");
    mv.visitLabel(signDone);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, sb, "append", "(Ljava/lang/String;)" + sbDesc, false);
    mv.visitVarInsn(Opcodes.ILOAD, 6);
    mv.visitIntInsn(Opcodes.BIPUSH, 10);
    mv.visitJumpInsn(Opcodes.IF_ICMPGE, noPad);
    mv.visitLdcInsn("0");
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, sb, "append", "(Ljava/lang/String;)" + sbDesc, false);
    mv.visitLabel(noPad);
    mv.visitVarInsn(Opcodes.ILOAD, 6);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, sb, "append", "(I)" + sbDesc, false);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, sb, "toString", "()Ljava/lang/String;", false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitFloorMod(ClassWriter cw) {
    // BigInteger floormod(BigInteger a, BigInteger b): Python-style modulo (sign follows b).
    //   BigInteger r = a.remainder(b);
    //   if (r.signum() != 0 && r.signum() != b.signum()) r = r.add(b);
    //   return r;
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "floormod",
            "(" + BIG_DESC + BIG_DESC + ")" + BIG_DESC,
            null,
            null);
    mv.visitCode();
    Label done = new Label();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, BIG, "remainder", "(" + BIG_DESC + ")" + BIG_DESC, false);
    mv.visitVarInsn(Opcodes.ASTORE, 2); // r

    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BIG, "signum", "()I", false);
    mv.visitJumpInsn(Opcodes.IFEQ, done);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BIG, "signum", "()I", false);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, BIG, "signum", "()I", false);
    mv.visitJumpInsn(Opcodes.IF_ICMPEQ, done);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitVarInsn(Opcodes.ALOAD, 1);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, BIG, "add", "(" + BIG_DESC + ")" + BIG_DESC, false);
    mv.visitVarInsn(Opcodes.ASTORE, 2);

    mv.visitLabel(done);
    mv.visitVarInsn(Opcodes.ALOAD, 2);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitFloat(ClassWriter cw) {
    // double float(Object value) { return Double.parseDouble(String.valueOf(value)); }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "float", "(Ljava/lang/Object;)D", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "java/lang/String",
        "valueOf",
        "(Ljava/lang/Object;)Ljava/lang/String;",
        false);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC, "java/lang/Double", "parseDouble", "(Ljava/lang/String;)D", false);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitStr(ClassWriter cw) {
    // String str(Object value) { return stringify(value); }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC,
            "str",
            "(Ljava/lang/Object;)Ljava/lang/String;",
            null,
            null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        CLASS_INTERNAL,
        "stringify",
        "(Ljava/lang/Object;)Ljava/lang/String;",
        false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitBool(ClassWriter cw) {
    // boolean bool(Object value) { return Boolean.parseBoolean(String.valueOf(value)); }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "bool", "(Ljava/lang/Object;)Z", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC,
        "java/lang/String",
        "valueOf",
        "(Ljava/lang/Object;)Ljava/lang/String;",
        false);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC, "java/lang/Boolean", "parseBoolean", "(Ljava/lang/String;)Z", false);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitAbs(ClassWriter cw) {
    // int abs(int v) { return Math.abs(v); }
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "abs", "(I)I", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ILOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "abs", "(I)I", false);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    // double abs(double v) { return Math.abs(v); }
    mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "abs", "(D)D", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "abs", "(D)D", false);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitMin(ClassWriter cw) {
    // int min(int a, int b) { return Math.min(a, b); }
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "min", "(II)I", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ILOAD, 0);
    mv.visitVarInsn(Opcodes.ILOAD, 1);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "min", "(II)I", false);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    // double min(double a, double b) { return Math.min(a, b); }
    mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "min", "(DD)D", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitVarInsn(Opcodes.DLOAD, 2);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "min", "(DD)D", false);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitMax(ClassWriter cw) {
    // int max(int a, int b) { return Math.max(a, b); }
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "max", "(II)I", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ILOAD, 0);
    mv.visitVarInsn(Opcodes.ILOAD, 1);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "max", "(II)I", false);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();

    // double max(double a, double b) { return Math.max(a, b); }
    mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "max", "(DD)D", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitVarInsn(Opcodes.DLOAD, 2);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "max", "(DD)D", false);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitRound(ClassWriter cw) {
    // BigInteger round(double v) {
    //   if (Math.abs(v) < 4.0E18) return BigInteger.valueOf(Math.round(v));
    //   return new BigDecimal(v).toBigInteger();   // so large a double is already integral
    // }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "round", "(D)" + BIG_DESC, null, null);
    mv.visitCode();
    Label large = new Label();
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "abs", "(D)D", false);
    mv.visitLdcInsn(4.0E18);
    mv.visitInsn(Opcodes.DCMPG);
    mv.visitJumpInsn(Opcodes.IFGE, large);
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "round", "(D)J", false);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, BIG, "valueOf", "(J)" + BIG_DESC, false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitLabel(large);
    mv.visitTypeInsn(Opcodes.NEW, "java/math/BigDecimal");
    mv.visitInsn(Opcodes.DUP);
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/math/BigDecimal", "<init>", "(D)V", false);
    mv.visitMethodInsn(
        Opcodes.INVOKEVIRTUAL, "java/math/BigDecimal", "toBigInteger", "()" + BIG_DESC, false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitSqrt(ClassWriter cw) {
    // double sqrt(double v) { return Math.sqrt(v); }
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "sqrt", "(D)D", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.DLOAD, 0);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Math", "sqrt", "(D)D", false);
    mv.visitInsn(Opcodes.DRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitRange(ClassWriter cw) {
    // int[] range(int start, int end, int step)
    // Computes count based on step direction, skips if count <= 0.
    MethodVisitor mv =
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "range", "(III)[I", null, null);
    mv.visitCode();

    Label stepPositive = new Label();
    Label countDone = new Label();
    Label zeroCount = new Label();
    Label fill = new Label();

    // if (step > 0) count = (end - start + step - 1) / step; else count = (start - end - step - 1)
    // / -step
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitJumpInsn(Opcodes.IFGT, stepPositive);

    // negative step: count = (start - end - step - 1) / (-step)
    mv.visitVarInsn(Opcodes.ILOAD, 0);
    mv.visitVarInsn(Opcodes.ILOAD, 1);
    mv.visitInsn(Opcodes.ISUB);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.ISUB);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.ISUB);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.INEG);
    mv.visitInsn(Opcodes.IDIV);
    mv.visitJumpInsn(Opcodes.GOTO, countDone);

    mv.visitLabel(stepPositive);
    // positive step: count = (end - start + step - 1) / step
    mv.visitVarInsn(Opcodes.ILOAD, 1);
    mv.visitVarInsn(Opcodes.ILOAD, 0);
    mv.visitInsn(Opcodes.ISUB);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.IADD);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.ISUB);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.IDIV);

    mv.visitLabel(countDone);
    // count <= 0 -> return empty array
    mv.visitInsn(Opcodes.DUP);
    mv.visitJumpInsn(Opcodes.IFLE, zeroCount);
    mv.visitIntInsn(Opcodes.NEWARRAY, Opcodes.T_INT);
    mv.visitJumpInsn(Opcodes.GOTO, fill);
    mv.visitLabel(zeroCount);
    mv.visitInsn(Opcodes.POP);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitIntInsn(Opcodes.NEWARRAY, Opcodes.T_INT);
    mv.visitInsn(Opcodes.ARETURN);

    // fill loop: start=start(done), arr != null
    // Note: after NEWARRAY, the count was consumed; we need arr on stack.
    // Simpler: re-derive values inside fill with a JVM loop using temps.
    mv.visitLabel(fill);
    mv.visitVarInsn(Opcodes.ASTORE, 3); // arr
    mv.visitVarInsn(Opcodes.ILOAD, 0); // current = start
    mv.visitVarInsn(Opcodes.ISTORE, 4);
    mv.visitInsn(Opcodes.ICONST_0); // i = 0
    mv.visitVarInsn(Opcodes.ISTORE, 5);

    Label loopStart = new Label();
    Label loopEnd = new Label();
    mv.visitLabel(loopStart);
    mv.visitVarInsn(Opcodes.ILOAD, 5);
    mv.visitVarInsn(Opcodes.ALOAD, 3);
    mv.visitInsn(Opcodes.ARRAYLENGTH);
    mv.visitJumpInsn(Opcodes.IF_ICMPGE, loopEnd);
    mv.visitVarInsn(Opcodes.ALOAD, 3);
    mv.visitVarInsn(Opcodes.ILOAD, 5);
    mv.visitVarInsn(Opcodes.ILOAD, 4);
    mv.visitInsn(Opcodes.IASTORE);
    mv.visitVarInsn(Opcodes.ILOAD, 4);
    mv.visitVarInsn(Opcodes.ILOAD, 2);
    mv.visitInsn(Opcodes.IADD);
    mv.visitVarInsn(Opcodes.ISTORE, 4);
    mv.visitVarInsn(Opcodes.ILOAD, 5);
    mv.visitInsn(Opcodes.ICONST_1);
    mv.visitInsn(Opcodes.IADD);
    mv.visitVarInsn(Opcodes.ISTORE, 5);
    mv.visitJumpInsn(Opcodes.GOTO, loopStart);
    mv.visitLabel(loopEnd);
    mv.visitVarInsn(Opcodes.ALOAD, 3);
    mv.visitInsn(Opcodes.ARETURN);

    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitSum(ClassWriter cw) {
    // BigInteger sum(int[] arr) { long s = 0; for (int v : arr) s += v; return valueOf(s); }
    // A long cannot overflow here: an array holds at most 2^31 ints of magnitude <= 2^31.
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "sum", "([I)" + BIG_DESC, null, null);
    mv.visitCode();
    mv.visitInsn(Opcodes.LCONST_0);
    mv.visitVarInsn(Opcodes.LSTORE, 1); // s (slots 1-2)
    Label loop = new Label();
    Label end = new Label();
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitVarInsn(Opcodes.ISTORE, 3); // i
    mv.visitLabel(loop);
    mv.visitVarInsn(Opcodes.ILOAD, 3);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ARRAYLENGTH);
    mv.visitJumpInsn(Opcodes.IF_ICMPGE, end);
    mv.visitVarInsn(Opcodes.LLOAD, 1);
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitVarInsn(Opcodes.ILOAD, 3);
    mv.visitInsn(Opcodes.IALOAD);
    mv.visitInsn(Opcodes.I2L);
    mv.visitInsn(Opcodes.LADD);
    mv.visitVarInsn(Opcodes.LSTORE, 1);
    mv.visitIincInsn(3, 1);
    mv.visitJumpInsn(Opcodes.GOTO, loop);
    mv.visitLabel(end);
    mv.visitVarInsn(Opcodes.LLOAD, 1);
    mv.visitMethodInsn(Opcodes.INVOKESTATIC, BIG, "valueOf", "(J)" + BIG_DESC, false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitOrd(ClassWriter cw) {
    // int ord(String s) { return s.charAt(0); }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "ord", "(Ljava/lang/String;)I", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ALOAD, 0);
    mv.visitInsn(Opcodes.ICONST_0);
    mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/String", "charAt", "(I)C", false);
    mv.visitInsn(Opcodes.IRETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }

  private static void emitChr(ClassWriter cw) {
    // String chr(int v) { return String.valueOf((char) v); }
    MethodVisitor mv =
        cw.visitMethod(
            Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "chr", "(I)Ljava/lang/String;", null, null);
    mv.visitCode();
    mv.visitVarInsn(Opcodes.ILOAD, 0);
    mv.visitInsn(Opcodes.I2C);
    mv.visitMethodInsn(
        Opcodes.INVOKESTATIC, "java/lang/String", "valueOf", "(C)Ljava/lang/String;", false);
    mv.visitInsn(Opcodes.ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }
}
