package xyz.spigotrce.gyalang.ast;

import java.math.BigInteger;

/** An integer literal. Gyalang ints are arbitrary precision, like Python's. */
public record IntLiteral(BigInteger value) implements Expr {
  public IntLiteral(long value) {
    this(BigInteger.valueOf(value));
  }
}
