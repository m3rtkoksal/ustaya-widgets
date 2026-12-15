import SwiftUI
import WidgetKit

struct Entry: TimelineEntry {
    enum State { case signedOut, ready(Stats?) }
    let date: Date
    let state: State
}

struct Provider: TimelineProvider {
    func placeholder(in context: Context) -> Entry {
        Entry(date: .now, state: .ready(.sample))
    }

    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) {
        if context.isPreview {
            completion(Entry(date: .now, state: .ready(Session.cachedStats ?? .sample)))
            return
        }
        Task { completion(await load()) }
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        Task {
            let entry = await load()
            completion(Timeline(entries: [entry], policy: .after(.now.addingTimeInterval(30 * 60))))
        }
    }

    private func load() async -> Entry {
        guard let token = Session.token else { return Entry(date: .now, state: .signedOut) }
        do {
            let stats = try await Api.stats(token: token)
            Session.cache(stats)
            return Entry(date: .now, state: .ready(stats))
        } catch let error as ApiError where error.status == 401 || error.status == 403 {
            Session.clear()
            return Entry(date: .now, state: .signedOut)
        } catch {
            return Entry(date: .now, state: .ready(Session.cachedStats))
        }
    }
}

@main
struct UstayaWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "UstayaBugun", provider: Provider()) { entry in
            EntryView(entry: entry)
        }
        .configurationDisplayName("Ustaya Bugün")
        .description("Teklifsiz iş, satış ve bugünün sayıları.")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
        .contentMarginsDisabled()
    }
}

private let openURL = URL(string: "ustayapanel://open")!
private let loginURL = URL(string: "ustayapanel://login")!

struct EntryView: View {
    @Environment(\.widgetFamily) private var family
    let entry: Entry

    var body: some View {
        switch entry.state {
        case .signedOut:
            SignedOutView()
                .containerBackground(Brand.navy, for: .widget)
                .widgetURL(loginURL)
        case .ready(let stats):
            Group {
                switch family {
                case .systemSmall: SmallView(s: stats).containerBackground(Brand.navy, for: .widget)
                case .systemMedium: MediumView(s: stats).containerBackground(Brand.background, for: .widget)
                default: LargeView(s: stats).containerBackground(Brand.background, for: .widget)
                }
            }
            .widgetURL(openURL)
        }
    }
}

private func n(_ value: Int?) -> String { Brand.number(value) }

private struct SignedOutView: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 8) {
                UstayaLogo(size: 28)
                Text("Ustaya").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
            }
            Spacer(minLength: 0)
            Text("Giriş yap").font(.system(size: 20, weight: .bold)).foregroundStyle(.white)
            Text("Sayılar için uygulamada bir kez giriş yap")
                .font(.system(size: 13, weight: .medium)).foregroundStyle(Brand.navyMuted).lineLimit(2)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .padding(18)
    }
}

private struct SmallView: View {
    let s: Stats?
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: 8) {
                UstayaLogo(size: 24)
                Text("Bugün").font(.system(size: 14, weight: .bold)).foregroundStyle(.white)
            }
            Spacer(minLength: 0)
            Text(n(s?.unquoted))
                .font(.system(size: 42, weight: .heavy)).foregroundStyle(.white)
                .minimumScaleFactor(0.5).lineLimit(1).contentTransition(.numericText())
            Text("teklifsiz iş").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
            Text("\(n(s?.quotesGiven)) teklif verildi").font(.system(size: 12, weight: .medium)).foregroundStyle(Brand.navyMuted).lineLimit(1)
            Text("\(n(s?.salesToday)) satış").font(.system(size: 12, weight: .bold)).foregroundStyle(Brand.orangeOnNavy).lineLimit(1)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .padding(14)
    }
}

private struct MediumView: View {
    let s: Stats?
    var body: some View {
        HStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 8) {
                    UstayaLogo(size: 28)
                    Text("Bugün").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
                }
                Spacer(minLength: 0)
                Text(n(s?.unquoted))
                    .font(.system(size: 36, weight: .heavy)).foregroundStyle(.white)
                    .minimumScaleFactor(0.5).lineLimit(1)
                Text("teklifsiz iş").font(.system(size: 13, weight: .bold)).foregroundStyle(.white)
                Text("\(n(s?.quotesGiven)) teklif verildi").font(.system(size: 12, weight: .medium)).foregroundStyle(Brand.navyMuted).lineLimit(1)
                Text("\(n(s?.salesToday)) satış").font(.system(size: 12, weight: .bold)).foregroundStyle(Brand.orangeOnNavy).lineLimit(1)
            }
            .padding(16)
            .frame(width: 148, alignment: .leading)
            .frame(maxHeight: .infinity)
            .background(Brand.navy, in: UnevenRoundedRectangle(bottomTrailingRadius: 28, topTrailingRadius: 28))

            VStack(spacing: 8) {
                CardRow(("Toplam üye", s?.members), ("Açılan iş", s?.jobsOpened), compact: true)
                CardRow(("Yeni müşteri", s?.customersJoined), ("Yeni usta", s?.craftsmenJoined), compact: true)
            }
            .padding(12)
        }
    }
}

private struct LargeView: View {
    let s: Stats?
    var body: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 10) {
                    UstayaLogo(size: 32)
                    Text("Bugün").font(.system(size: 17, weight: .heavy)).foregroundStyle(.white)
                    Spacer()
                    Text(Date.now, format: .dateTime.weekday(.abbreviated).day().month(.abbreviated))
                        .environment(\.locale, Locale(identifier: "tr_TR"))
                        .font(.system(size: 13, weight: .semibold)).foregroundStyle(Brand.navyMuted)
                }
                HStack(spacing: 14) {
                    Text(n(s?.unquoted))
                        .font(.system(size: 46, weight: .heavy)).foregroundStyle(.white)
                        .lineLimit(1).minimumScaleFactor(0.6)
                    VStack(alignment: .leading, spacing: 5) {
                        Text("teklifsiz iş").font(.system(size: 15, weight: .bold)).foregroundStyle(.white)
                        Text("Teklif bekliyor")
                            .font(.system(size: 11, weight: .heavy)).foregroundStyle(.white)
                            .padding(.horizontal, 10).padding(.vertical, 3)
                            .background(Brand.orange, in: Capsule())
                    }
                    Spacer(minLength: 8)
                    VStack(alignment: .trailing, spacing: 2) {
                        HStack(alignment: .firstTextBaseline, spacing: 4) {
                            Text(n(s?.salesToday)).font(.system(size: 22, weight: .heavy)).foregroundStyle(.white).lineLimit(1)
                            Text("satış").font(.system(size: 13, weight: .semibold)).foregroundStyle(Brand.navyMuted)
                        }
                        HStack(alignment: .firstTextBaseline, spacing: 4) {
                            Text(n(s?.quotesGiven)).font(.system(size: 22, weight: .heavy)).foregroundStyle(.white).lineLimit(1)
                            Text("teklif").font(.system(size: 13, weight: .semibold)).foregroundStyle(Brand.navyMuted)
                        }
                    }
                    .padding(.leading, 14)
                    .overlay(alignment: .leading) { Rectangle().fill(.white.opacity(0.16)).frame(width: 1) }
                }
            }
            .padding(.horizontal, 20).padding(.top, 18).padding(.bottom, 20)
            .background(Brand.navy, in: UnevenRoundedRectangle(bottomLeadingRadius: 28, bottomTrailingRadius: 28))

            VStack(spacing: 8) {
                CardRow(("Toplam üye", s?.members), ("Açılan iş", s?.jobsOpened))
                CardRow(("Yeni müşteri", s?.customersJoined), ("Yeni usta", s?.craftsmenJoined))
                CardRow(("Tamamlanan iş", s?.jobsCompleted), ("İptal edilen", s?.jobsCancelled))
            }
            .padding(.horizontal, 16).padding(.top, 14).padding(.bottom, 16)
        }
    }
}

private struct CardRow: View {
    let a: (String, Int?)
    let b: (String, Int?)
    var compact = false

    init(_ a: (String, Int?), _ b: (String, Int?), compact: Bool = false) {
        self.a = a
        self.b = b
        self.compact = compact
    }

    var body: some View {
        HStack(spacing: 8) {
            card(a)
            card(b)
        }
    }

    private func card(_ item: (String, Int?)) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Spacer(minLength: 0)
            Text(n(item.1))
                .font(.system(size: compact ? 19 : 22, weight: .heavy)).foregroundStyle(Brand.ink)
                .lineLimit(1).minimumScaleFactor(0.6).contentTransition(.numericText())
            Text(item.0)
                .font(.system(size: compact ? 11 : 12, weight: .semibold)).foregroundStyle(Brand.muted).lineLimit(1)
        }
        .padding(.horizontal, compact ? 10 : 12).padding(.vertical, 8)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .background(Brand.card, in: RoundedRectangle(cornerRadius: compact ? 16 : 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: compact ? 16 : 18, style: .continuous).stroke(Brand.line, lineWidth: 1))
    }
}
