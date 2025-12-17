plugins {
    id("java")
}

group = "dhkthn"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    // Logging
    implementation("ch.qos.logback:logback-classic:1.5.22")

    // SQLite Driver
    implementation("org.xerial:sqlite-jdbc:3.51.1.0")

    // --- SỬA LẠI PHẦN LOMBOK Ở ĐÂY ---
    // 1. compileOnly: Chỉ dùng khi code (không đóng gói vào file jar cuối cùng -> nhẹ hơn)
    compileOnly("org.projectlombok:lombok:1.18.42")
    // 2. annotationProcessor: BẮT BUỘC để Lombok sinh ra code (fix lỗi thiếu Constructor)
    annotationProcessor("org.projectlombok:lombok:1.18.42")
    // ----------------------------------
}