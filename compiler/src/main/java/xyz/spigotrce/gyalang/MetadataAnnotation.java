package xyz.spigotrce.gyalang;

import java.util.List;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/**
 * Generates the {@code xyz.spigotrce.gyalang.runtime.Metadata} annotation (the Gyalang counterpart
 * of {@code kotlin.Metadata}) and stamps it onto every compiled class.
 *
 * <p>The annotation has RUNTIME retention, so tools and reflection can read Gyalang-level
 * information that the JVM bytecode alone does not keep (original types, static vs instance
 * methods, the entry class). The annotation class itself is emitted next to the program, so
 * compiled output stays self-contained.
 *
 * <ul>
 *   <li>{@code k}: kind, {@code 1} = regular class, {@code 2} = entry class ({@code Main})
 *   <li>{@code mv}: metadata version {@code [major, minor, patch]}
 *   <li>{@code src}: original Gyalang source file name
 *   <li>{@code fields}: {@code "name:type"} per declared field
 *   <li>{@code methods}: {@code "[static ]name(param:type[=default],...)->returnType"}
 * </ul>
 */
final class MetadataAnnotation {
  static final String INTERNAL = "xyz/spigotrce/gyalang/runtime/Metadata";
  static final String DESCRIPTOR = "L" + INTERNAL + ";";
  static final int[] VERSION = {1, 0, 0};
  static final int KIND_CLASS = 1;
  static final int KIND_ENTRY = 2;

  private MetadataAnnotation() {}

  static byte[] generate() {
    ClassWriter cw = new ClassWriter(0);
    cw.visit(
        Opcodes.V1_8,
        Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE | Opcodes.ACC_ANNOTATION,
        INTERNAL,
        null,
        "java/lang/Object",
        new String[] {"java/lang/annotation/Annotation"});

    AnnotationVisitor retention = cw.visitAnnotation("Ljava/lang/annotation/Retention;", true);
    retention.visitEnum("value", "Ljava/lang/annotation/RetentionPolicy;", "RUNTIME");
    retention.visitEnd();

    AnnotationVisitor target = cw.visitAnnotation("Ljava/lang/annotation/Target;", true);
    AnnotationVisitor targets = target.visitArray("value");
    targets.visitEnum(null, "Ljava/lang/annotation/ElementType;", "TYPE");
    targets.visitEnd();
    target.visitEnd();

    element(cw, "k", "()I");
    element(cw, "mv", "()[I");
    element(cw, "src", "()Ljava/lang/String;");
    element(cw, "fields", "()[Ljava/lang/String;");
    element(cw, "methods", "()[Ljava/lang/String;");

    cw.visitEnd();
    return cw.toByteArray();
  }

  private static void element(ClassWriter cw, String name, String descriptor) {
    cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, name, descriptor, null, null)
        .visitEnd();
  }

  /** Stamps the annotation onto the class being written. */
  static void annotate(
      ClassWriter cw, int kind, String source, List<String> fields, List<String> methods) {
    AnnotationVisitor av = cw.visitAnnotation(DESCRIPTOR, true);
    av.visit("k", kind);
    AnnotationVisitor mv = av.visitArray("mv");
    for (int part : VERSION) {
      mv.visit(null, part);
    }
    mv.visitEnd();
    av.visit("src", source);
    stringArray(av, "fields", fields);
    stringArray(av, "methods", methods);
    av.visitEnd();
  }

  private static void stringArray(AnnotationVisitor av, String name, List<String> values) {
    AnnotationVisitor array = av.visitArray(name);
    for (String value : values) {
      array.visit(null, value);
    }
    array.visitEnd();
  }
}
