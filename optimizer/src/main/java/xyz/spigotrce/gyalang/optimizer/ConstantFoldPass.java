package xyz.spigotrce.gyalang.optimizer;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import xyz.spigotrce.gyalang.ast.Assignment;
import xyz.spigotrce.gyalang.ast.BinExpr;
import xyz.spigotrce.gyalang.ast.Block;
import xyz.spigotrce.gyalang.ast.BoolLiteral;
import xyz.spigotrce.gyalang.ast.CallExpr;
import xyz.spigotrce.gyalang.ast.Expr;
import xyz.spigotrce.gyalang.ast.ExprStmt;
import xyz.spigotrce.gyalang.ast.FloatLiteral;
import xyz.spigotrce.gyalang.ast.ForStmt;
import xyz.spigotrce.gyalang.ast.Identifier;
import xyz.spigotrce.gyalang.ast.IntLiteral;
import xyz.spigotrce.gyalang.ast.NamedArg;
import xyz.spigotrce.gyalang.ast.Program;
import xyz.spigotrce.gyalang.ast.Stmt;
import xyz.spigotrce.gyalang.ast.UnaryExpr;

public class ConstantFoldPass implements OptimizationPass {

  @Override
  public String getName() {
    return "ConstantFold";
  }

  @Override
  public Program run(Program program) {
    List<Stmt> folded = new ArrayList<>();
    for (Stmt stmt : program.statements()) {
      folded.add(foldStmt(stmt));
    }
    return new Program(folded);
  }

  private Stmt foldStmt(Stmt stmt) {
    if (stmt instanceof ExprStmt(Expr expr)
        && expr instanceof CallExpr(Expr callee, List<Expr> arguments, List<NamedArg> keywords)
        && callee instanceof Identifier(String name)) {
      List<Expr> foldedArgs = new ArrayList<>();
      for (Expr arg : arguments) {
        foldedArgs.add(foldExpr(arg));
      }
      List<NamedArg> foldedKw = new ArrayList<>();
      for (NamedArg kw : keywords) {
        foldedKw.add(new NamedArg(kw.name(), foldExpr(kw.value())));
      }
      return new ExprStmt(new CallExpr(callee, foldedArgs, foldedKw));
    }
    if (stmt instanceof Assignment(String name, Expr value)) {
      return new Assignment(name, foldExpr(value));
    }
    if (stmt instanceof Block(List<Stmt> statements)) {
      List<Stmt> inner = new ArrayList<>();
      for (Stmt s : statements) {
        inner.add(foldStmt(s));
      }
      return new Block(inner);
    }
    if (stmt instanceof ForStmt(String variable, String type, Expr iterable, Block body)) {
      return new ForStmt(variable, type, foldExpr(iterable), (Block) foldStmt(body));
    }
    return stmt;
  }

  public Expr foldExpr(Expr expr) {
    if (expr instanceof BinExpr(BinExpr.Op op, Expr left1, Expr right1)) {
      Expr left = foldExpr(left1);
      Expr right = foldExpr(right1);
      if (left instanceof IntLiteral(BigInteger value)
          && right instanceof IntLiteral(BigInteger value2)) {
        Expr result = foldIntBin(op, value, value2);
        return result != null ? result : new BinExpr(op, left, right);
      }
      if (left instanceof FloatLiteral(double value)
          && right instanceof FloatLiteral(double value1)) {
        Expr result = foldFloatBin(op, value, value1);
        return result != null ? result : new BinExpr(op, left, right);
      }
      return new BinExpr(op, left, right);
    }
    if (expr instanceof UnaryExpr(UnaryExpr.Op op, Expr operand1)) {
      Expr operand = foldExpr(operand1);
      if (op == UnaryExpr.Op.NEG && operand instanceof IntLiteral(BigInteger value)) {
        return new IntLiteral(value.negate());
      }
      return new UnaryExpr(op, operand);
    }
    return expr;
  }

  private Expr foldIntBin(BinExpr.Op op, BigInteger left, BigInteger right) {
    return switch (op) {
      case ADD -> new IntLiteral(left.add(right));
      case SUB -> new IntLiteral(left.subtract(right));
      case MUL -> new IntLiteral(left.multiply(right));
      // like Python: "/" is true division (float), "//" and "%" floor so that
      // a == (a // b) * b + a % b
      case DIV -> right.signum() != 0 ? new FloatLiteral(trueDiv(left, right)) : null;
      case FLOORDIV -> right.signum() != 0 ? new IntLiteral(floorDiv(left, right)) : null;
      case MOD -> right.signum() != 0 ? new IntLiteral(floorMod(left, right)) : null;
      case EQ -> new BoolLiteral(left.compareTo(right) == 0);
      case NEQ -> new BoolLiteral(left.compareTo(right) != 0);
      case LT -> new BoolLiteral(left.compareTo(right) < 0);
      case GT -> new BoolLiteral(left.compareTo(right) > 0);
      case LTE -> new BoolLiteral(left.compareTo(right) <= 0);
      case GTE -> new BoolLiteral(left.compareTo(right) >= 0);
      default -> null;
    };
  }

  private static double trueDiv(BigInteger a, BigInteger b) {
    return new java.math.BigDecimal(a)
        .divide(new java.math.BigDecimal(b), java.math.MathContext.DECIMAL128)
        .doubleValue();
  }

  private static BigInteger floorDiv(BigInteger a, BigInteger b) {
    BigInteger[] qr = a.divideAndRemainder(b);
    boolean adjust = qr[1].signum() != 0 && qr[1].signum() != b.signum();
    return adjust ? qr[0].subtract(BigInteger.ONE) : qr[0];
  }

  private static BigInteger floorMod(BigInteger a, BigInteger b) {
    BigInteger r = a.remainder(b);
    return r.signum() != 0 && r.signum() != b.signum() ? r.add(b) : r;
  }

  private Expr foldFloatBin(BinExpr.Op op, double left, double right) {
    return switch (op) {
      case ADD -> new FloatLiteral(left + right);
      case SUB -> new FloatLiteral(left - right);
      case MUL -> new FloatLiteral(left * right);
      case DIV -> new FloatLiteral(left / right);
      case FLOORDIV -> new FloatLiteral(Math.floor(left / right));
      case EQ -> new BoolLiteral(left == right);
      case NEQ -> new BoolLiteral(left != right);
      case LT -> new BoolLiteral(left < right);
      case GT -> new BoolLiteral(left > right);
      case LTE -> new BoolLiteral(left <= right);
      case GTE -> new BoolLiteral(left >= right);
      default -> null;
    };
  }
}
