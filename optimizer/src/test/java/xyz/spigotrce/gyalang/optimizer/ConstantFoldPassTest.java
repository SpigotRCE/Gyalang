package xyz.spigotrce.gyalang.optimizer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigInteger;
import java.util.List;
import org.junit.jupiter.api.Test;
import xyz.spigotrce.gyalang.ast.Assignment;
import xyz.spigotrce.gyalang.ast.BinExpr;
import xyz.spigotrce.gyalang.ast.BoolLiteral;
import xyz.spigotrce.gyalang.ast.CallExpr;
import xyz.spigotrce.gyalang.ast.Expr;
import xyz.spigotrce.gyalang.ast.ExprStmt;
import xyz.spigotrce.gyalang.ast.FloatLiteral;
import xyz.spigotrce.gyalang.ast.Identifier;
import xyz.spigotrce.gyalang.ast.IntLiteral;
import xyz.spigotrce.gyalang.ast.Program;
import xyz.spigotrce.gyalang.ast.Stmt;
import xyz.spigotrce.gyalang.ast.UnaryExpr;

class ConstantFoldPassTest {

  private final ConstantFoldPass pass = new ConstantFoldPass();

  @Test
  void foldsIntegerAddition() {
    Program input =
        new Program(
            List.of(printStmt(new BinExpr(BinExpr.Op.ADD, new IntLiteral(2), new IntLiteral(3)))));
    Program result = pass.run(input);
    Expr folded = printedValue(result.statements().getFirst());
    assertInstanceOf(IntLiteral.class, folded);
    assertEquals(BigInteger.valueOf(5), ((IntLiteral) folded).value());
  }

  @Test
  void foldsIntegersBeyondLongRange() {
    Program input =
        new Program(
            List.of(
                printStmt(
                    new BinExpr(
                        BinExpr.Op.ADD, new IntLiteral(Long.MAX_VALUE), new IntLiteral(1)))));
    Expr folded = printedValue(pass.run(input).statements().getFirst());
    assertEquals(
        new BigInteger("9223372036854775808"), ((IntLiteral) folded).value());
  }

  @Test
  void foldsDivisionAndModuloLikePython() {
    Expr trueDiv =
        printedValue(
            pass.run(
                    new Program(
                        List.of(
                            printStmt(
                                new BinExpr(
                                    BinExpr.Op.DIV, new IntLiteral(-7), new IntLiteral(2))))))
                .statements()
                .getFirst());
    assertEquals(-3.5, ((FloatLiteral) trueDiv).value());
    Expr div =
        printedValue(
            pass.run(
                    new Program(
                        List.of(
                            printStmt(
                                new BinExpr(
                                    BinExpr.Op.FLOORDIV, new IntLiteral(-7), new IntLiteral(2))))))
                .statements()
                .getFirst());
    Expr mod =
        printedValue(
            pass.run(
                    new Program(
                        List.of(
                            printStmt(
                                new BinExpr(
                                    BinExpr.Op.MOD, new IntLiteral(-7), new IntLiteral(2))))))
                .statements()
                .getFirst());
    assertEquals(BigInteger.valueOf(-4), ((IntLiteral) div).value());
    assertEquals(BigInteger.ONE, ((IntLiteral) mod).value());
  }

  @Test
  void leavesConstantDivisionByZeroUnfolded() {
    Program input =
        new Program(
            List.of(
                printStmt(new BinExpr(BinExpr.Op.DIV, new IntLiteral(1), new IntLiteral(0)))));
    Expr result = printedValue(pass.run(input).statements().getFirst());
    assertInstanceOf(BinExpr.class, result);
  }

  private static Stmt printStmt(Expr value) {
    return new ExprStmt(new CallExpr(new Identifier("print"), List.of(value)));
  }

  private static Expr printedValue(Stmt stmt) {
    ExprStmt exprStmt = assertInstanceOf(ExprStmt.class, stmt);
    CallExpr call = assertInstanceOf(CallExpr.class, exprStmt.expr());
    return call.arguments().getFirst();
  }

  @Test
  void foldsNestedArithmetic() {
    // (1 + 2) * 3
    Expr expr =
        new BinExpr(
            BinExpr.Op.MUL,
            new BinExpr(BinExpr.Op.ADD, new IntLiteral(1), new IntLiteral(2)),
            new IntLiteral(3));
    Program input = new Program(List.of(printStmt(expr)));
    Program result = pass.run(input);
    Expr folded = printedValue(result.statements().getFirst());
    assertInstanceOf(IntLiteral.class, folded);
    assertEquals(BigInteger.valueOf(9), ((IntLiteral) folded).value());
  }

  @Test
  void foldsFloatAddition() {
    Expr expr = new BinExpr(BinExpr.Op.ADD, new FloatLiteral(1.5), new FloatLiteral(2.5));
    Program input = new Program(List.of(printStmt(expr)));
    Program result = pass.run(input);
    Expr folded = printedValue(result.statements().getFirst());
    assertInstanceOf(FloatLiteral.class, folded);
    assertEquals(4.0, ((FloatLiteral) folded).value());
  }

  @Test
  void foldsComparisons() {
    Expr expr = new BinExpr(BinExpr.Op.LT, new IntLiteral(1), new IntLiteral(2));
    Program input = new Program(List.of(printStmt(expr)));
    Program result = pass.run(input);
    Expr folded = printedValue(result.statements().getFirst());
    assertInstanceOf(BoolLiteral.class, folded);
    assertTrue(((BoolLiteral) folded).value());
  }

  @Test
  void foldsNegation() {
    Expr expr = new UnaryExpr(UnaryExpr.Op.NEG, new IntLiteral(7));
    Program input = new Program(List.of(printStmt(expr)));
    Program result = pass.run(input);
    Expr folded = printedValue(result.statements().getFirst());
    assertInstanceOf(IntLiteral.class, folded);
    assertEquals(BigInteger.valueOf(-7), ((IntLiteral) folded).value());
  }

  @Test
  void doesNotFoldNonConstantExpressions() {
    Expr expr = new BinExpr(BinExpr.Op.ADD, new Identifier("x"), new IntLiteral(1));
    Program input = new Program(List.of(printStmt(expr)));
    Program result = pass.run(input);
    Expr folded = printedValue(result.statements().getFirst());
    assertInstanceOf(BinExpr.class, folded);
  }

  @Test
  void foldsAssignmentValue() {
    Assignment assign =
        new Assignment("x", new BinExpr(BinExpr.Op.MUL, new IntLiteral(3), new IntLiteral(4)));
    Program input = new Program(List.of(assign));
    Program result = pass.run(input);
    Assignment folded = (Assignment) result.statements().getFirst();
    assertInstanceOf(IntLiteral.class, folded.value());
    assertEquals(BigInteger.valueOf(12), ((IntLiteral) folded.value()).value());
  }
}
