import UIKit

enum PdfReport {
    /// Writes a simple A4 maintenance report to a temp file and returns its URL.
    static func build(property: Property, tasks: [MTask], history: [HistoryItem]) -> URL? {
        let fmt = DateFormatter()
        fmt.dateStyle = .medium
        let page = CGRect(x: 0, y: 0, width: 595, height: 842)
        let renderer = UIGraphicsPDFRenderer(bounds: page)
        let body: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 11)]
        let head: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 14)]
        let title: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 20)]
        let red: [NSAttributedString.Key: Any] = [.font: UIFont.systemFont(ofSize: 11), .foregroundColor: UIColor.systemRed]

        let data = renderer.pdfData { ctx in
            var y: CGFloat = 40
            ctx.beginPage()
            func line(_ text: String, _ attrs: [NSAttributedString.Key: Any] = body, gap: CGFloat = 16) {
                if y > 800 { ctx.beginPage(); y = 40 }
                (text as NSString).draw(in: CGRect(x: 40, y: y, width: 515, height: gap + 4), withAttributes: attrs)
                y += gap
            }
            line("Maintenance report", title, gap: 30)
            line(property.name, head, gap: 20)
            if !property.address.isEmpty { line(property.address) }
            line("Generated \(fmt.string(from: Date()))", gap: 28)

            line("Open tasks (\(tasks.count))", head, gap: 22)
            if tasks.isEmpty { line("None") }
            let now = Date()
            for t in tasks.sorted(by: { $0.due < $1.due }) {
                let overdue = t.due < now
                line("- \(t.title)  (\(t.category))  due \(fmt.string(from: t.due))\(overdue ? "  [OVERDUE]" : "")", overdue ? red : body)
            }
            y += 10
            line("Completed work log (last \(min(history.count, 100)))", head, gap: 22)
            if history.isEmpty { line("None") }
            for h in history.prefix(100) {
                line("- \(fmt.string(from: h.done))  \(h.title)  (\(h.category))")
            }
        }
        let safe = property.name.replacingOccurrences(of: "[^A-Za-z0-9_-]", with: "_", options: .regularExpression)
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("BuildLog-\(safe.isEmpty ? "property" : safe).pdf")
        do { try data.write(to: url); return url } catch { return nil }
    }
}
