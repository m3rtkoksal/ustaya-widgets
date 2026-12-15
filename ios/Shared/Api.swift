import Foundation

/// Widget'ın gösterdiği sayılar. API'de olmayan değer nil kalır, ekranda "—" görünür.
struct Stats: Codable, Equatable {
    var unquoted: Int
    var salesToday: Int?
    var members: Int?
    var jobsOpened: Int
    var quotesGiven: Int
    var jobsCompleted: Int?
    var jobsCancelled: Int?
    var customersJoined: Int?
    var craftsmenJoined: Int?
    var fetchedAt: Date

    static let sample = Stats(
        unquoted: 4, salesToday: 3, members: 858, jobsOpened: 1, quotesGiven: 0,
        jobsCompleted: 0, jobsCancelled: 1, customersJoined: 1, craftsmenJoined: 11, fetchedAt: .now
    )
}

struct ApiError: Error, LocalizedError {
    let status: Int
    let message: String
    var errorDescription: String? { message }
}

enum Api {
    static let base = URL(string: "https://api.mika.technology")!
    static let panel = URL(string: "https://ustaya-panel.onrender.com/")!
    private static let istanbul = TimeZone(identifier: "Europe/Istanbul")!

    static func login(email: String, password: String) async throws -> (token: String, role: String) {
        let body = try JSONSerialization.data(withJSONObject: ["email": email, "password": password])
        let json = try await call("POST", "/auth/login", token: nil, body: body)
        guard let token = json["accessToken"] as? String, !token.isEmpty else {
            throw ApiError(status: 500, message: "Giriş yanıtı geçersiz.")
        }
        let role = (json["user"] as? [String: Any])?["role"] as? String ?? ""
        return (token, role)
    }

    /// Panelin "Bugün" sayfasının kullandığı uçlar. Oturum düşerse ApiError(status: 401).
    static func stats(token: String) async throws -> Stats {
        async let today = call("GET", "/admin/jobs/today", token: token)
        async let unquoted = call("GET", "/admin/jobs/unquoted?page=1&limit=1&olderThanHours=0", token: token)
        async let customers = total("/admin/users?page=1&limit=1&role=CUSTOMER", token: token)
        async let craftsmen = total("/admin/users?page=1&limit=1&role=CRAFTSMAN", token: token)
        async let sales = salesToday(token: token)

        let t = try await today
        let u = try await unquoted
        guard let jobsOpened = whole(t["jobsOpened"]),
              let quotesGiven = whole(t["quotesGiven"]),
              let unquotedTotal = whole((u["meta"] as? [String: Any])?["total"])
        else { throw ApiError(status: 500, message: "Sayılar okunamadı.") }

        let c = try await customers
        let k = try await craftsmen
        return Stats(
            unquoted: unquotedTotal,
            salesToday: try await sales,
            members: c.flatMap { c in k.map { c + $0 } },
            jobsOpened: jobsOpened,
            quotesGiven: quotesGiven,
            jobsCompleted: whole(t["jobsCompleted"]),
            jobsCancelled: whole(t["jobsCancelled"]),
            customersJoined: whole(t["customersJoined"]),
            craftsmenJoined: whole(t["craftsmenJoined"]),
            fetchedAt: .now
        )
    }

    private static func total(_ path: String, token: String) async throws -> Int? {
        let json = try await call("GET", path, token: token)
        return whole((json["meta"] as? [String: Any])?["total"])
    }

    /// Bugün (İstanbul saatiyle) yapılan paket satışı. Uç yoksa (404) nil.
    private static func salesToday(token: String) async throws -> Int? {
        let json: [String: Any]
        do {
            json = try await call("GET", "/admin/offer-credit-purchases?page=1&limit=100", token: token)
        } catch let error as ApiError where error.status == 404 {
            return nil
        }
        guard let items = json["items"] as? [[String: Any]] else { return nil }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = istanbul
        let precise = ISO8601DateFormatter()
        precise.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        let plain = ISO8601DateFormatter()
        return items.filter { item in
            guard let text = item["createdAt"] as? String,
                  let date = precise.date(from: text) ?? plain.date(from: text) else { return false }
            return calendar.isDateInToday(date)
        }.count
    }

    private static func call(_ method: String, _ path: String, token: String?, body: Data? = nil) async throws -> [String: Any] {
        guard let url = URL(string: path, relativeTo: base) else {
            throw ApiError(status: 0, message: "Adres geçersiz.")
        }
        var request = URLRequest(url: url, timeoutInterval: 15)
        request.httpMethod = method
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        if let body {
            request.httpBody = body
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }
        let data: Data
        let response: URLResponse
        do {
            (data, response) = try await URLSession.shared.data(for: request)
        } catch {
            throw ApiError(status: 0, message: "Sunucuya ulaşılamadı.")
        }
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any] ?? [:]
        guard (200..<300).contains(status) else {
            let fallback = status == 401 ? "Oturum gerekli. Lütfen giriş yapın." : "İstek tamamlanamadı."
            let message = (json["message"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? fallback
            throw ApiError(status: status, message: message)
        }
        return json
    }

    private static func whole(_ value: Any?) -> Int? {
        guard let number = value as? NSNumber, CFGetTypeID(number) != CFBooleanGetTypeID() else { return nil }
        let double = number.doubleValue
        guard double >= 0, double.rounded() == double else { return nil }
        return number.intValue
    }
}
