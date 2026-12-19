import { createRequire } from 'node:module'
import ts from 'typescript'

const { parse } = createRequire(
    new URL('../../apps/ontoaxis-web/package.json', import.meta.url)
)('vue/compiler-sfc')

export function scanScripts(file) {
    const { path, source } = file
    if (!path.endsWith('.vue')) return scanBlock(file, source, path, 0)
    const { descriptor, errors } = parse(source, { filename: path })
    if (errors.length) throw new Error(path + ' ' + errors[0].message)
    for (const block of [descriptor.script, descriptor.scriptSetup]) {
        if (!block) continue
        scanBlock(
            file,
            block.content,
            path + '.' + (block.lang || 'js'),
            block.loc.start.line - 1
        )
    }
}

function unwrap(node) {
    while (
        node &&
        (ts.isParenthesizedExpression(node) ||
            ts.isAwaitExpression(node) ||
            ts.isAsExpression(node) ||
            ts.isNonNullExpression(node))
    )
        node = node.expression
    return node
}

// 只向参数方向计数，忽略构建器或集合管道的接收者。
function callDepth(node) {
    const call = unwrap(node)
    if (!call || !ts.isCallExpression(call)) return 0
    const receiver = call.expression
    if (!call.arguments.length && ts.isPropertyAccessExpression(receiver))
        return 0
    if (
        ts.isPropertyAccessExpression(receiver) &&
        (ts.isCallExpression(receiver.expression) ||
            ts.isNewExpression(receiver.expression))
    )
        return 0
    return call.arguments.length === 1 ? 1 + callDepth(call.arguments[0]) : 1
}

function singleCall(body) {
    if (ts.isBlock(body)) {
        if (body.statements.length !== 1) return
        const [statement] = body.statements
        if (
            !ts.isExpressionStatement(statement) &&
            !ts.isReturnStatement(statement)
        )
            return
        body = statement.expression
    }
    const call = unwrap(body)
    if (!call || !ts.isCallExpression(call) || call.questionDotToken) return
    if (
        !call.arguments.every(
            (arg) =>
                ts.isIdentifier(arg) ||
                ts.isLiteralExpression(arg) ||
                [
                    ts.SyntaxKind.NullKeyword,
                    ts.SyntaxKind.TrueKeyword,
                    ts.SyntaxKind.FalseKeyword,
                ].includes(arg.kind)
        )
    )
        return
    return call
}

function recordFunction(node, emit, offset) {
    let declaration = node
    if (ts.isArrowFunction(node) || ts.isFunctionExpression(node)) {
        declaration = node.parent
        if (
            !ts.isVariableDeclaration(declaration) &&
            !ts.isPropertyDeclaration(declaration)
        )
            return
    }
    if (!declaration.name || !ts.isIdentifier(declaration.name) || !node.body)
        return
    const member = ts.isClassLike(declaration.parent)
    let scope = member ? declaration.parent : declaration
    while (
        !ts.isClassLike(scope) &&
        !ts.isBlock(scope) &&
        !ts.isSourceFile(scope)
    )
        scope = scope.parent
    const call = singleCall(node.body)
    const target = call?.expression
    let next = ''
    if (target && !member && ts.isIdentifier(target)) next = target.text
    if (
        target &&
        member &&
        ts.isPropertyAccessExpression(target) &&
        target.expression.kind === ts.SyntaxKind.ThisKeyword
    )
        next = target.name.text
    emit(
        declaration.name,
        'method',
        offset + '-' + scope.kind + '-' + scope.pos,
        declaration.name.text,
        node.parameters.length,
        next,
        call?.arguments.length
    )
}

function statementCalls(statement) {
    if (ts.isVariableStatement(statement)) {
        return statement.declarationList.declarations
            .map((d) => unwrap(d.initializer))
            .filter((node) => node && ts.isCallExpression(node))
    }
    if (
        !ts.isExpressionStatement(statement) &&
        !ts.isReturnStatement(statement)
    )
        return []
    let value = unwrap(statement.expression)
    if (
        value &&
        ts.isBinaryExpression(value) &&
        value.operatorToken.kind === ts.SyntaxKind.EqualsToken
    )
        value = unwrap(value.right)
    return value && ts.isCallExpression(value) ? [value] : []
}

function scanBlock(file, source, name, offset) {
    const tree = ts.createSourceFile(name, source, ts.ScriptTarget.Latest, true)
    const line = (pos) =>
        offset + 1 + tree.getLineAndCharacterOfPosition(pos).line
    const emit = (node, rule, ...args) =>
        file.facts.push([line(node.getStart(tree)), rule, ...args])
    const [error] = tree.parseDiagnostics
    if (error)
        throw new Error(
            file.path +
                ':' +
                line(error.start) +
                ' ' +
                ts.flattenDiagnosticMessageText(error.messageText, ' ')
        )
    const reported = new WeakSet()
    function visit(node) {
        if (
            ts.isSourceFile(node) ||
            ts.isBlock(node) ||
            ts.isCaseClause(node) ||
            ts.isDefaultClause(node)
        ) {
            let lastLine = -1
            for (const statement of node.statements) {
                const calls = statementCalls(statement)
                if (!calls.length) lastLine = -1
                for (const call of calls) {
                    if (lastLine === line(call.getStart(tree)))
                        emit(call, 'parallel')
                    lastLine = line(call.end)
                }
            }
        }
        if (ts.isFunctionLike(node) && node.body)
            recordFunction(node, emit, offset)
        if (ts.isArrowFunction(node) && !ts.isBlock(node.body)) {
            const body = unwrap(node.body)
            if (
                ts.isBinaryExpression(body) &&
                body.operatorToken.kind === ts.SyntaxKind.CommaToken
            )
                emit(node, 'steps')
            else if (callDepth(body) >= 3) {
                emit(node, 'steps')
                reported.add(body)
            }
        }
        if (ts.isCallExpression(node)) {
            const depth = callDepth(node)
            if (depth > 1) {
                reported.add(unwrap(node.arguments[0]))
                if (!reported.has(node))
                    emit(
                        node,
                        'nested',
                        depth,
                        node.getText(tree).replace(/\s/g, '').length
                    )
            }
        }
        ts.forEachChild(node, visit)
    }
    visit(tree)
}
