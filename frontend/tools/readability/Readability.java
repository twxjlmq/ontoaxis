import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

/**
 * 使用 JDK 语法树提取调用关系和语句位置，按文件序号返回给可读性检查器。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class Readability extends TreeScanner<Void, Void> {

	private static final Pattern SPACE = Pattern.compile("\\s+");

	private static final Set<String> BOUNDARIES = Set.of("Transactional", "PreAuthorize", "PostAuthorize", "Async",
			"Cacheable", "Secured");

	private final CompilationUnitTree unit;

	private final SourcePositions positions;

	private final String source;

	// 外层已报告的同一条入参链只提示一次。
	private final Set<Tree> reported = new HashSet<>();

	private long scope;

	private Readability(CompilationUnitTree unit, SourcePositions positions) throws Exception {
		this.unit = unit;
		this.positions = positions;
		this.source = unit.getSourceFile().getCharContent(false).toString();
	}

	/** 每行一个 Base64 文件，序号与 Node 传入的文件数组一致。 */
	public static void main(String[] args) throws Exception {
		var reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.US_ASCII));
		List<JavaFileObject> files = new ArrayList<>();
		String encoded;
		while ((encoded = reader.readLine()) != null) {
			var content = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
			var uri = URI.create("string:///" + files.size() + ".java");
			files.add(new SimpleJavaFileObject(uri, JavaFileObject.Kind.SOURCE) {
				@Override
				public CharSequence getCharContent(boolean ignoreEncodingErrors) {
					return content;
				}
			});
		}
		var compiler = ToolProvider.getSystemJavaCompiler();
		JavacTask task = (JavacTask) compiler.getTask(null, null, diagnostic -> {
			if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
				System.out.println(index(diagnostic.getSource()) + "\t" + diagnostic.getLineNumber() + "\tsyntax");
			}
		}, List.of("-proc:none"), null, files);
		var positions = Trees.instance(task).getSourcePositions();
		for (var unit : task.parse()) {
			var scanner = new Readability(unit, positions);
			scanner.scan(unit, null);
		}
	}

	private static String index(JavaFileObject file) {
		return file.toUri().getPath().substring(1).replace(".java", "");
	}

	private long line(long position) {
		return unit.getLineMap().getLineNumber(position);
	}

	private void emit(Tree node, String fact) {
		long start = positions.getStartPosition(unit, node);
		System.out.println(index(unit.getSourceFile()) + "\t" + line(start) + "\t" + fact);
	}

	@Override
	public Void visitClass(ClassTree node, Void unused) {
		long parent = scope;
		scope = positions.getStartPosition(unit, node);
		super.visitClass(node, unused);
		scope = parent;
		return null;
	}

	@Override
	public Void visitMethod(MethodTree node, Void unused) {
		if (node.getBody() == null || node.getReturnType() == null) {
			return super.visitMethod(node, unused);
		}
		boolean boundary = false;
		boolean override = false;
		for (var annotation : node.getModifiers().getAnnotations()) {
			String type = annotation.getAnnotationType().toString();
			String name = type.substring(type.lastIndexOf('.') + 1);
			boundary |= BOUNDARIES.contains(name);
			override |= name.equals("Override");
		}
		var statements = node.getBody().getStatements();
		String next = "\t";
		if (!boundary && statements.size() == 1) {
			next = forwardedCall(statements.getFirst());
		}
		emit(node, "method\t" + scope + "\t" + node.getName() + "\t" + node.getParameters().size() + "\t" + next
				+ "\t" + override);
		return super.visitMethod(node, unused);
	}

	/** 只识别同类方法的直接委托，不把计算、条件或其他对象的方法当作转发。 */
	private String forwardedCall(StatementTree statement) {
		if (!(statement instanceof ExpressionStatementTree || statement instanceof ReturnTree)
				|| !(expression(statement) instanceof MethodInvocationTree call)) {
			return "\t";
		}
		for (var argument : call.getArguments()) {
			if (!(argument instanceof IdentifierTree || argument instanceof LiteralTree)) {
				return "\t";
			}
		}
		var target = call.getMethodSelect();
		if (target instanceof IdentifierTree id) {
			return id.getName() + "\t" + call.getArguments().size();
		}
		if (target instanceof MemberSelectTree member && member.getExpression().toString().equals("this")) {
			return member.getIdentifier() + "\t" + call.getArguments().size();
		}
		return "\t";
	}

	private ExpressionTree expression(StatementTree statement) {
		return switch (statement) {
			case ExpressionStatementTree action -> action.getExpression();
			case ReturnTree result -> result.getExpression();
			case VariableTree variable -> variable.getInitializer();
			default -> null;
		};
	}

	@Override
	public Void visitBlock(BlockTree node, Void unused) {
		long previous = -1;
		for (var statement : node.getStatements()) {
			ExpressionTree value = expression(statement);
			if (value instanceof AssignmentTree assignment) {
				value = assignment.getExpression();
			}
			if (value instanceof MethodInvocationTree) {
				if (previous == line(positions.getStartPosition(unit, statement))) {
					emit(statement, "parallel");
				}
				previous = line(positions.getEndPosition(unit, statement));
			}
			else {
				previous = -1;
			}
		}
		return super.visitBlock(node, unused);
	}

	/** 仅沿直接入参遍历，链式调用不增加嵌套深度。 */
	private int callDepth(Tree tree) {
		if (tree instanceof ParenthesizedTree group) {
			return callDepth(group.getExpression());
		}
		if (!(tree instanceof MethodInvocationTree call)) {
			return 0;
		}
		if (call.getMethodSelect() instanceof MemberSelectTree member
				&& (member.getExpression() instanceof MethodInvocationTree || member.getExpression() instanceof NewClassTree)) {
			return 0;
		}
		if (call.getArguments().isEmpty() && call.getMethodSelect() instanceof MemberSelectTree) {
			return 0;
		}
		for (var argument : call.getArguments()) {
			if (argument instanceof LiteralTree literal && literal.getValue() instanceof String text
					&& text.contains("\n")) {
				return 0;
			}
		}
		if (call.getArguments().size() == 1) {
			return 1 + callDepth(call.getArguments().getFirst());
		}
		return 1;
	}

	private void markReported(Tree node) {
		while (node instanceof ParenthesizedTree group) {
			node = group.getExpression();
		}
		this.reported.add(node);
	}

	private String text(Tree node) {
		int start = (int) positions.getStartPosition(unit, node);
		int end = (int) positions.getEndPosition(unit, node);
		return source.substring(start, end);
	}

	@Override
	public Void visitLambdaExpression(LambdaExpressionTree node, Void unused) {
		if (callDepth(node.getBody()) >= 3) {
			emit(node, "steps");
			markReported(node.getBody());
		}
		return super.visitLambdaExpression(node, unused);
	}

	@Override
	public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
		int depth = callDepth(node);
		if (depth > 1) {
			markReported(node.getArguments().getFirst());
			if (!this.reported.remove(node)) {
				int width = SPACE.matcher(text(node)).replaceAll("").length();
				emit(node, "nested\t" + depth + "\t" + width);
			}
		}
		return super.visitMethodInvocation(node, unused);
	}

}
