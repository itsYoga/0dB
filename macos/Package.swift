// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "ZeroDbMac",
    platforms: [
        .macOS(.v13),
    ],
    products: [
        .executable(name: "ZeroDbMac", targets: ["ZeroDbMac"]),
    ],
    targets: [
        .target(
            name: "CZeroDb",
            path: "Sources/CZeroDb",
            publicHeadersPath: "include"
        ),
        .executableTarget(
            name: "ZeroDbMac",
            dependencies: ["CZeroDb"],
            path: "Sources/ZeroDbMac",
            linkerSettings: [
                .unsafeFlags([
                    "-L../target/release",
                    "-lzerodb_ffi",
                ]),
                .linkedFramework("CoreAudio"),
                .linkedFramework("AudioToolbox"),
                .linkedFramework("AppKit"),
            ]
        ),
    ]
)
