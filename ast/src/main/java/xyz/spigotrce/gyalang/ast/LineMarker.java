package xyz.spigotrce.gyalang.ast;

/**
 * Pseudo-statement carrying the 1-based source line of the statement that follows it. It has no
 * runtime effect; the code generator turns it into a JVM line-number entry so stack traces point at
 * the original source file.
 */
public record LineMarker(int line) implements Stmt {}
