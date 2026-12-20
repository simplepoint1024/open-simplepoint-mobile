import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

private enum MarkdownBlockItem: Identifiable {
    case heading(id: String, level: Int, text: String)
    case paragraph(id: String, text: String)
    case codeBlock(id: String, language: String, code: String)
    case quote(id: String, text: String)
    case bullet(id: String, marker: String, text: String)
    case table(id: String, headers: [String], rows: [[String]])
    case divider(id: String)

    var id: String {
        switch self {
        case .heading(let id, _, _): return id
        case .paragraph(let id, _): return id
        case .codeBlock(let id, _, _): return id
        case .quote(let id, _): return id
        case .bullet(let id, _, _): return id
        case .table(let id, _, _): return id
        case .divider(let id): return id
        }
    }
}

/// Safe GFM Markdown renderer for SwiftUI covering headings, inline bold/italic/code/links,
/// fenced code blocks with copy, blockquotes, lists, dividers, and horizontal-scrolling pipe tables.
struct SimpleMarkdownView: View {
    @Environment(\.spTheme) private var theme
    let markdown: String
    var onOpenLink: ((String) -> Void)? = nil

    var body: some View {
        let blocks = parseBlocks(markdown)
        VStack(alignment: .leading, spacing: 8) {
            ForEach(blocks) { block in
                switch block {
                case .heading(_, let level, let text):
                    inlineText(text)
                        .font(level == 1 ? .title3.weight(.bold) : (level == 2 ? .headline.weight(.bold) : .subheadline.weight(.semibold)))
                        .foregroundStyle(theme.palette.onSurface)
                case .paragraph(_, let text):
                    inlineText(text)
                        .font(.subheadline)
                        .foregroundStyle(theme.palette.onSurface)
                        .fixedSize(horizontal: false, vertical: true)
                case .quote(_, let text):
                    HStack(alignment: .top, spacing: 8) {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(theme.palette.primary)
                            .frame(width: 3)
                        inlineText(text)
                            .font(.subheadline.italic())
                            .foregroundStyle(theme.palette.onSurfaceVariant)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(theme.palette.surfaceContainer)
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                case .bullet(_, let marker, let text):
                    HStack(alignment: .top, spacing: 6) {
                        Text(marker)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(theme.palette.primary)
                        inlineText(text)
                            .font(.subheadline)
                            .foregroundStyle(theme.palette.onSurface)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                case .codeBlock(_, let language, let code):
                    VStack(alignment: .leading, spacing: 0) {
                        HStack {
                            Text(language.isEmpty ? "code" : language)
                                .font(.caption2.monospaced())
                                .foregroundStyle(theme.palette.onSurfaceVariant)
                            Spacer()
                            Button {
                                #if canImport(UIKit)
                                UIPasteboard.general.string = code
                                #endif
                            } label: {
                                Label("复制", systemImage: "doc.on.doc")
                                    .font(.caption2)
                                    .foregroundStyle(theme.palette.primary)
                            }
                            .buttonStyle(.plain)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(theme.palette.outlineVariant.opacity(0.35))

                        ScrollView(.horizontal, showsIndicators: false) {
                            Text(code)
                                .font(.caption.monospaced())
                                .foregroundStyle(theme.palette.onSurface)
                                .textSelection(.enabled)
                                .padding(10)
                        }
                    }
                    .background(theme.palette.surfaceContainer)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 10, style: .continuous)
                            .stroke(theme.palette.outlineVariant, lineWidth: 1)
                    )
                case .table(_, let headers, let rows):
                    ScrollView(.horizontal, showsIndicators: false) {
                        VStack(alignment: .leading, spacing: 0) {
                            HStack(spacing: 12) {
                                ForEach(Array(headers.enumerated()), id: \.offset) { _, header in
                                    Text(header)
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(theme.palette.onSurface)
                                        .frame(width: 115, alignment: .leading)
                                }
                            }
                            .padding(.horizontal, 8)
                            .padding(.vertical, 6)
                            .background(theme.palette.surfaceContainer)

                            ForEach(Array(rows.enumerated()), id: \.offset) { _, row in
                                Divider()
                                HStack(spacing: 12) {
                                    ForEach(Array(headers.indices), id: \.self) { colIdx in
                                        Text(colIdx < row.count ? row[colIdx] : "")
                                            .font(.caption)
                                            .foregroundStyle(theme.palette.onSurface)
                                            .frame(width: 115, alignment: .leading)
                                    }
                                }
                                .padding(.horizontal, 8)
                                .padding(.vertical, 6)
                            }
                        }
                    }
                    .background(theme.palette.surface)
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 8, style: .continuous)
                            .stroke(theme.palette.outlineVariant, lineWidth: 1)
                    )
                case .divider:
                    Divider()
                }
            }
        }
        .environment(\.openURL, OpenURLAction { url in
            let str = url.absoluteString
            if let handler = onOpenLink {
                handler(str)
                return .handled
            }
            return .systemAction
        })
    }

    private func inlineText(_ raw: String) -> Text {
        if let attributed = try? AttributedString(
            markdown: raw,
            options: AttributedString.MarkdownParsingOptions(interpretedSyntax: .inlineOnlyPreservingWhitespace)
        ) {
            return Text(attributed)
        }
        return Text(raw)
    }

    private func parseBlocks(_ raw: String) -> [MarkdownBlockItem] {
        let lines = raw.replacingOccurrences(of: "\r\n", with: "\n").components(separatedBy: "\n")
        var result: [MarkdownBlockItem] = []
        var para: [String] = []
        var i = 0
        var seq = 0

        func flushPara() {
            if !para.isEmpty {
                seq += 1
                result.append(.paragraph(id: "p-\(seq)", text: para.joined(separator: "\n")))
                para.removeAll()
            }
        }

        while i < lines.count {
            let line = lines[i]
            let trimmed = line.trimmingCharacters(in: .whitespaces)
            if trimmed.isEmpty {
                flushPara()
                i += 1
            } else if trimmed.hasPrefix("```") {
                flushPara()
                let lang = String(trimmed.dropFirst(3)).trimmingCharacters(in: .whitespaces)
                var codeLines: [String] = []
                i += 1
                while i < lines.count && !lines[i].trimmingCharacters(in: .whitespaces).hasPrefix("```") {
                    codeLines.append(lines[i])
                    i += 1
                }
                if i < lines.count { i += 1 }
                seq += 1
                result.append(.codeBlock(id: "c-\(seq)", language: lang, code: codeLines.joined(separator: "\n")))
            } else if trimmed == "---" || trimmed == "***" || trimmed == "___" {
                flushPara()
                seq += 1
                result.append(.divider(id: "d-\(seq)"))
                i += 1
            } else if trimmed.hasPrefix("### ") {
                flushPara()
                seq += 1
                result.append(.heading(id: "h-\(seq)", level: 3, text: String(trimmed.dropFirst(4))))
                i += 1
            } else if trimmed.hasPrefix("## ") {
                flushPara()
                seq += 1
                result.append(.heading(id: "h-\(seq)", level: 2, text: String(trimmed.dropFirst(3))))
                i += 1
            } else if trimmed.hasPrefix("# ") {
                flushPara()
                seq += 1
                result.append(.heading(id: "h-\(seq)", level: 1, text: String(trimmed.dropFirst(2))))
                i += 1
            } else if trimmed.hasPrefix(">") {
                flushPara()
                var qLines: [String] = []
                while i < lines.count && lines[i].trimmingCharacters(in: .whitespaces).hasPrefix(">") {
                    let q = lines[i].trimmingCharacters(in: .whitespaces).dropFirst().trimmingCharacters(in: .whitespaces)
                    qLines.append(q)
                    i += 1
                }
                seq += 1
                result.append(.quote(id: "q-\(seq)", text: qLines.joined(separator: "\n")))
            } else if trimmed.hasPrefix("- ") || trimmed.hasPrefix("* ") || trimmed.hasPrefix("• ") {
                flushPara()
                seq += 1
                result.append(.bullet(id: "b-\(seq)", marker: "•", text: String(trimmed.dropFirst(2))))
                i += 1
            } else if let dotRange = trimmed.range(of: #"^\d+\.\s+"#, options: .regularExpression) {
                flushPara()
                seq += 1
                let marker = String(trimmed[dotRange]).trimmingCharacters(in: .whitespaces)
                let body = String(trimmed[dotRange.upperBound...])
                result.append(.bullet(id: "o-\(seq)", marker: marker, text: body))
                i += 1
            } else if trimmed.hasPrefix("|"),
                      i + 1 < lines.count,
                      lines[i + 1].trimmingCharacters(in: .whitespaces).hasPrefix("|"),
                      lines[i + 1].contains("---") {
                flushPara()
                let headers = splitPipeRow(trimmed)
                i += 2
                var rows: [[String]] = []
                while i < lines.count && lines[i].trimmingCharacters(in: .whitespaces).hasPrefix("|") {
                    rows.append(splitPipeRow(lines[i]))
                    i += 1
                }
                seq += 1
                result.append(.table(id: "t-\(seq)", headers: headers, rows: rows))
            } else {
                para.append(line)
                i += 1
            }
        }
        flushPara()
        return result
    }

    private func splitPipeRow(_ line: String) -> [String] {
        var s = line.trimmingCharacters(in: .whitespaces)
        if s.hasPrefix("|") { s = String(s.dropFirst()) }
        if s.hasSuffix("|") { s = String(s.dropLast()) }
        return s.components(separatedBy: "|").map { $0.trimmingCharacters(in: .whitespaces) }
    }
}
