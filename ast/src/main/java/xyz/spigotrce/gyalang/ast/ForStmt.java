package xyz.spigotrce.gyalang.ast;

public record ForStmt(String variable, String type, Expr iterable, Block body) implements Stmt {
  public ForStmt(String variable, Expr iterable, Block body) {
    this(variable, null, iterable, body);
  }
}
