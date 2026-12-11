import AppKit
import SwiftUI

// The Totality mark, same geometry as the logo and the website (web/src/eclipse.ts):
// 100×100 grid, corona ring 50→38, moon r=28. The ring ends at 12 o'clock and
// reaches back `fraction` of a turn; the gap right after 12 is the time left.
// At 5/6 it is exactly the logo.

enum Eclipse {
    static let logoFraction = 5.0 / 6.0

    /// Point on a circle of radius r (grid units) at `turn` (0 = 12 o'clock, clockwise), y down.
    static func point(_ r: CGFloat, _ turn: Double, in rect: CGRect) -> CGPoint {
        let s = min(rect.width, rect.height) / 100
        let a = turn * 2 * .pi
        return CGPoint(x: rect.midX + r * s * CGFloat(sin(a)), y: rect.midY - r * s * CGFloat(cos(a)))
    }

    /// Ring outline as a polygon (fine enough to be smooth at any size).
    static func ringPolygon(fraction: Double, outer: CGFloat = 50, inner: CGFloat = 38, in rect: CGRect) -> [CGPoint] {
        let f = min(1, max(0, fraction))
        guard f > 0 else { return [] }
        let steps = max(8, Int(f * 240))
        let start = 1 - f
        let outerArc = (0...steps).map { point(outer, start + f * Double($0) / Double(steps), in: rect) }
        let innerArc = (0...steps).reversed().map { point(inner, start + f * Double($0) / Double(steps), in: rect) }
        return outerArc + innerArc
    }
}

/// SwiftUI shape of the corona ring. y-down coordinates, same formulas as the web.
struct CoronaRing: Shape {
    var fraction: Double
    var outer: CGFloat = 50
    var inner: CGFloat = 38

    var animatableData: Double {
        get { fraction }
        set { fraction = newValue }
    }

    func path(in rect: CGRect) -> Path {
        var p = Path()
        if fraction >= 0.9999 {
            let s = min(rect.width, rect.height) / 100
            p.addEllipse(in: CGRect(x: rect.midX - outer * s, y: rect.midY - outer * s, width: outer * 2 * s, height: outer * 2 * s))
            p.addEllipse(in: CGRect(x: rect.midX - inner * s, y: rect.midY - inner * s, width: inner * 2 * s, height: inner * 2 * s))
            return p
        }
        let pts = Eclipse.ringPolygon(fraction: fraction, outer: outer, inner: inner, in: rect)
        guard let first = pts.first else { return p }
        p.move(to: first)
        pts.dropFirst().forEach { p.addLine(to: $0) }
        p.closeSubpath()
        return p
    }
}

/// The logo mark (ring + moon) in one colour.
struct EclipseMark: View {
    var fraction: Double = Eclipse.logoFraction
    var color: Color = .primary

    var body: some View {
        GeometryReader { geo in
            let s = min(geo.size.width, geo.size.height) / 100
            ZStack {
                CoronaRing(fraction: fraction).fill(color, style: FillStyle(eoFill: true))
                Circle().fill(color).frame(width: 56 * s, height: 56 * s)
            }
            .frame(width: geo.size.width, height: geo.size.height)
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

/// The session view of the mark: a black moon in a black sky, only visible through
/// its corona, which fills and glows as time passes.
struct LiveEclipse: View {
    var fraction: Double

    var body: some View {
        ZStack {
            CoronaRing(fraction: 1).fill(Brand.penumbra, style: FillStyle(eoFill: true))
            CoronaRing(fraction: fraction)
                .fill(Brand.corona, style: FillStyle(eoFill: true))
                .shadow(color: Brand.corona.opacity(0.55), radius: 4)
                .shadow(color: Brand.corona.opacity(0.25), radius: 16)
                .animation(.linear(duration: 1), value: fraction)
        }
        .aspectRatio(1, contentMode: .fit)
    }
}

extension Eclipse {
    /// Template image for the menu bar (macOS tints it for light/dark menu bars).
    static func menuBarImage(fraction: Double, size: CGFloat = 18) -> NSImage {
        let image = NSImage(size: NSSize(width: size, height: size), flipped: true) { rect in
            NSColor.black.setFill()
            let r = rect.insetBy(dx: 1, dy: 1)
            let ring = NSBezierPath()
            if fraction >= 0.9999 {
                let s = min(r.width, r.height) / 100
                ring.appendOval(in: NSRect(x: r.midX - 50 * s, y: r.midY - 50 * s, width: 100 * s, height: 100 * s))
                ring.appendOval(in: NSRect(x: r.midX - 38 * s, y: r.midY - 38 * s, width: 76 * s, height: 76 * s))
                ring.windingRule = .evenOdd
            } else {
                let pts = Eclipse.ringPolygon(fraction: fraction, in: r)
                if let first = pts.first {
                    ring.move(to: first)
                    pts.dropFirst().forEach { ring.line(to: $0) }
                    ring.close()
                }
            }
            ring.fill()
            let s = min(r.width, r.height) / 100
            NSBezierPath(ovalIn: NSRect(x: r.midX - 28 * s, y: r.midY - 28 * s, width: 56 * s, height: 56 * s)).fill()
            return true
        }
        image.isTemplate = true
        return image
    }
}

enum Brand {
    static let daylight = Color(red: 0xEE / 255, green: 0xEE / 255, blue: 0xEA / 255)
    static let corona = Color(red: 0xFA / 255, green: 0xFA / 255, blue: 0xF8 / 255)
    static let halflight = Color(red: 0x8D / 255, green: 0x8D / 255, blue: 0x91 / 255)
    static let penumbra = Color(red: 0x2C / 255, green: 0x2C / 255, blue: 0x30 / 255)
    static let umbra = Color(red: 0x0E / 255, green: 0x0E / 255, blue: 0x10 / 255)
}
