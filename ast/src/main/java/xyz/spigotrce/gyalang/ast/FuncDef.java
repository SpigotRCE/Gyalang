package xyz.spigotrce.gyalang.ast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record FuncDef(String name, List<Param> parameters, Block body, String returnType)
    implements Stmt {
  public FuncDef(String name, List<Param> parameters, Block body) {
    this(name, parameters, body, null);
  }

  public FuncDef(String name, List<Param> parameters, Block body, String returnType) {
    this.name = name;
    this.parameters = new ArrayList<>(parameters);
    this.body = body;
    this.returnType = returnType;
  }

  @Override
  public List<Param> parameters() {
    return Collections.unmodifiableList(parameters);
  }
}
