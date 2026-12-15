import SwiftUI
import UIKit

/// Ustaya tasarım sistemi renkleri.
enum Brand {
    static let orange = Color(hex: 0xEA580C)
    static let background = Color(light: 0xF5F6F9, dark: 0x0A0F1C)
    static let card = Color(light: 0xFFFFFF, dark: 0x151C2E)
    static let line = Color(light: 0xE3E7EE, dark: 0x252E44)
    static let ink = Color(light: 0x0F1729, dark: 0xF1F4F9)
    static let muted = Color(light: 0x5F687C, dark: 0x9AA3B7)
    static let navyMuted = Color(hex: 0xAAB3C5)
    static let orangeOnNavy = Color(hex: 0xFB923C)
    static let navy = LinearGradient(
        colors: [Color(light: 0x0E1628, dark: 0x18223A), Color(light: 0x0B1220, dark: 0x121A2E)],
        startPoint: .top, endPoint: .bottom
    )

    static func number(_ value: Int?) -> String {
        guard let value else { return "—" }
        return value.formatted(.number.locale(Locale(identifier: "tr_TR")))
    }
}

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }

    init(light: UInt32, dark: UInt32) {
        self.init(uiColor: UIColor { traits in
            let hex = traits.userInterfaceStyle == .dark ? dark : light
            return UIColor(
                red: CGFloat((hex >> 16) & 0xFF) / 255,
                green: CGFloat((hex >> 8) & 0xFF) / 255,
                blue: CGFloat(hex & 0xFF) / 255,
                alpha: 1
            )
        })
    }
}

/// Ustaya ikonu: panelin favicon.svg'si (1024 birimlik), yuvarlak köşeli turuncu kare.
struct UstayaLogo: View {
    var size: CGFloat

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: size * 0.28, style: .continuous).fill(Brand.orange)
            UShape().fill(.white)
        }
        .frame(width: size, height: size)
        .accessibilityLabel("Ustaya")
    }

    private struct UShape: Shape {
        func path(in rect: CGRect) -> Path {
            let s = rect.width / 1024
            func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: rect.minX + x * s, y: rect.minY + y * s) }
            var path = Path()
            path.move(to: p(295, 277))
            path.addLine(to: p(425, 277))
            path.addLine(to: p(425, 617))
            path.addLine(to: p(599, 617))
            path.addLine(to: p(599, 277))
            path.addLine(to: p(729, 277))
            path.addLine(to: p(729, 617))
            path.addArc(center: p(599, 617), radius: 130 * s, startAngle: .degrees(0), endAngle: .degrees(90), clockwise: false)
            path.addLine(to: p(295, 747))
            path.closeSubpath()
            return path
        }
    }
}
