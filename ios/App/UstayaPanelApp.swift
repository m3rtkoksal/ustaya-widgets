import SwiftUI
import UIKit
import WidgetKit

@main
struct UstayaPanelApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    // Widget'a dokununca: paneli Brave'de aç, Brave yoksa varsayılan tarayıcıda.
                    if url.host == "open" { openPanel() }
                }
        }
    }
}

@MainActor
func openPanel() {
    let encoded = Api.panel.absoluteString.addingPercentEncoding(withAllowedCharacters: .alphanumerics) ?? ""
    if let brave = URL(string: "brave://open-url?url=\(encoded)"), UIApplication.shared.canOpenURL(brave) {
        UIApplication.shared.open(brave)
    } else {
        UIApplication.shared.open(Api.panel)
    }
}

struct ContentView: View {
    @State private var signedInAs: String? = Session.token == nil ? nil : Session.email
    @State private var email = ""
    @State private var password = ""
    @State private var busy = false
    @State private var message: String?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 12) {
                    UstayaLogo(size: 40)
                    Text("Ustaya Panel").font(.system(size: 26, weight: .heavy)).foregroundStyle(Brand.ink)
                }
                .padding(.bottom, 8)

                if let signedInAs {
                    Text("Giriş yapıldı: \(signedInAs)").font(.body).foregroundStyle(Brand.ink)
                    Text("Ana ekrana uzun bas, + ile \"Ustaya Bugün\" widget'ını ekle. Sayılar yaklaşık 30 dakikada bir yenilenir.")
                        .font(.subheadline).foregroundStyle(Brand.muted)
                    Button {
                        WidgetCenter.shared.reloadAllTimelines()
                        message = "Widget yenilendi."
                    } label: {
                        Text("Widget'ı şimdi yenile").frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent).tint(Brand.orange).controlSize(.large)
                    Button("Paneli aç") { openPanel() }
                        .buttonStyle(.bordered).controlSize(.large).frame(maxWidth: .infinity)
                    Button("Çıkış yap", role: .destructive) {
                        Session.clear()
                        self.signedInAs = nil
                        message = nil
                        WidgetCenter.shared.reloadAllTimelines()
                    }
                    .frame(maxWidth: .infinity)
                } else {
                    Text("Widget'ın sayıları gösterebilmesi için panel hesabınla bir kez giriş yap. Şifren telefonda saklanmaz.")
                        .font(.subheadline).foregroundStyle(Brand.muted)
                    TextField("E-posta", text: $email)
                        .textContentType(.username).keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never).autocorrectionDisabled()
                        .padding(14).background(Brand.card, in: RoundedRectangle(cornerRadius: 14))
                    SecureField("Şifre", text: $password)
                        .textContentType(.password)
                        .padding(14).background(Brand.card, in: RoundedRectangle(cornerRadius: 14))
                    Button {
                        Task { await signIn() }
                    } label: {
                        Text(busy ? "Giriş yapılıyor…" : "Giriş yap").frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent).tint(Brand.orange).controlSize(.large)
                    .disabled(busy || email.trimmingCharacters(in: .whitespaces).isEmpty || password.isEmpty)
                }

                if let message {
                    Text(message).font(.subheadline).foregroundStyle(Brand.ink)
                }
            }
            .padding(24)
        }
        .background(Brand.background.ignoresSafeArea())
    }

    private func signIn() async {
        busy = true
        message = nil
        defer { busy = false }
        let typedEmail = email.trimmingCharacters(in: .whitespaces)
        do {
            let result = try await Api.login(email: typedEmail, password: password)
            guard result.role == "ADMIN" || result.role == "VIEWER" else {
                message = "Bu hesap panele giremiyor."
                return
            }
            Session.save(token: result.token, email: typedEmail)
            password = ""
            signedInAs = typedEmail
            WidgetCenter.shared.reloadAllTimelines()
        } catch {
            message = error.localizedDescription
        }
    }
}
