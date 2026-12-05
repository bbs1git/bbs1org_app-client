#!/usr/bin/env python3
from __future__ import annotations

import hashlib
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
PROJECT = ROOT / "BBS1.xcodeproj"

SWIFT_FILES = [
    "BBS1App.swift",
    "AppDelegate.swift",
    "AppRouter.swift",
    "NotificationPreferences.swift",
    "NotificationAuthorization.swift",
    "NotificationEngine.swift",
    "BackgroundRefresh.swift",
    "ContentView.swift",
    "WebView.swift",
    "NotificationSettingsView.swift",
]


def oid(name: str) -> str:
    return hashlib.md5(name.encode("utf-8")).hexdigest()[:24].upper()


def q(value: str) -> str:
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"') + '"'


main_group = oid("group:main")
app_group = oid("group:app")
products_group = oid("group:products")
project_object = oid("project")
target = oid("target")
product = oid("product")
sources_phase = oid("phase:sources")
frameworks_phase = oid("phase:frameworks")
resources_phase = oid("phase:resources")
project_debug = oid("config:project:debug")
project_release = oid("config:project:release")
target_debug = oid("config:target:debug")
target_release = oid("config:target:release")
project_configs = oid("configlist:project")
target_configs = oid("configlist:target")

swift_refs = {name: oid("ref:" + name) for name in SWIFT_FILES}
swift_builds = {name: oid("build:" + name) for name in SWIFT_FILES}
info_ref = oid("ref:Info.plist")
privacy_ref = oid("ref:PrivacyInfo.xcprivacy")
privacy_build = oid("build:PrivacyInfo.xcprivacy")
assets_ref = oid("ref:Assets.xcassets")
assets_build = oid("build:Assets.xcassets")

lines: list[str] = []
add = lines.append

add("// !$*UTF8*$!")
add("{")
add("\tarchiveVersion = 1;")
add("\tclasses = {")
add("\t};")
add("\tobjectVersion = 56;")
add("\tobjects = {")
add("")
add("/* Begin PBXBuildFile section */")
for name in SWIFT_FILES:
    add(
        f"\t\t{swift_builds[name]} /* {name} in Sources */ = "
        f"{{isa = PBXBuildFile; fileRef = {swift_refs[name]} /* {name} */; }};"
    )
add(
    f"\t\t{assets_build} /* Assets.xcassets in Resources */ = "
    f"{{isa = PBXBuildFile; fileRef = {assets_ref} /* Assets.xcassets */; }};"
)
add(
    f"\t\t{privacy_build} /* PrivacyInfo.xcprivacy in Resources */ = "
    f"{{isa = PBXBuildFile; fileRef = {privacy_ref} /* PrivacyInfo.xcprivacy */; }};"
)
add("/* End PBXBuildFile section */")
add("")
add("/* Begin PBXFileReference section */")
add(
    f"\t\t{product} /* BBS1.app */ = {{isa = PBXFileReference; "
    "explicitFileType = wrapper.application; includeInIndex = 0; "
    "path = BBS1.app; sourceTree = BUILT_PRODUCTS_DIR; };"
)
for name in SWIFT_FILES:
    add(
        f"\t\t{swift_refs[name]} /* {name} */ = {{isa = PBXFileReference; "
        f"lastKnownFileType = sourcecode.swift; path = {q(name)}; sourceTree = \"<group>\"; }};"
    )
add(
    f"\t\t{info_ref} /* Info.plist */ = {{isa = PBXFileReference; "
    "lastKnownFileType = text.plist.xml; path = Info.plist; sourceTree = \"<group>\"; };"
)
add(
    f"\t\t{privacy_ref} /* PrivacyInfo.xcprivacy */ = {{isa = PBXFileReference; "
    "lastKnownFileType = text.xml; path = PrivacyInfo.xcprivacy; sourceTree = \"<group>\"; };"
)
add(
    f"\t\t{assets_ref} /* Assets.xcassets */ = {{isa = PBXFileReference; "
    "lastKnownFileType = folder.assetcatalog; path = Assets.xcassets; sourceTree = \"<group>\"; };"
)
add("/* End PBXFileReference section */")
add("")
add("/* Begin PBXFrameworksBuildPhase section */")
add(f"\t\t{frameworks_phase} /* Frameworks */ = {{")
add("\t\t\tisa = PBXFrameworksBuildPhase;")
add("\t\t\tbuildActionMask = 2147483647;")
add("\t\t\tfiles = (")
add("\t\t\t);")
add("\t\t\trunOnlyForDeploymentPostprocessing = 0;")
add("\t\t};")
add("/* End PBXFrameworksBuildPhase section */")
add("")
add("/* Begin PBXGroup section */")
add(f"\t\t{main_group} = {{")
add("\t\t\tisa = PBXGroup;")
add("\t\t\tchildren = (")
add(f"\t\t\t\t{app_group} /* BBS1 */,")
add(f"\t\t\t\t{products_group} /* Products */,")
add("\t\t\t);")
add("\t\t\tsourceTree = \"<group>\";")
add("\t\t};")
add(f"\t\t{app_group} /* BBS1 */ = {{")
add("\t\t\tisa = PBXGroup;")
add("\t\t\tchildren = (")
for name in SWIFT_FILES:
    add(f"\t\t\t\t{swift_refs[name]} /* {name} */,")
add(f"\t\t\t\t{assets_ref} /* Assets.xcassets */,")
add(f"\t\t\t\t{privacy_ref} /* PrivacyInfo.xcprivacy */,")
add(f"\t\t\t\t{info_ref} /* Info.plist */,")
add("\t\t\t);")
add("\t\t\tpath = BBS1;")
add("\t\t\tsourceTree = \"<group>\";")
add("\t\t};")
add(f"\t\t{products_group} /* Products */ = {{")
add("\t\t\tisa = PBXGroup;")
add("\t\t\tchildren = (")
add(f"\t\t\t\t{product} /* BBS1.app */,")
add("\t\t\t);")
add("\t\t\tname = Products;")
add("\t\t\tsourceTree = \"<group>\";")
add("\t\t};")
add("/* End PBXGroup section */")
add("")
add("/* Begin PBXNativeTarget section */")
add(f"\t\t{target} /* BBS1 */ = {{")
add("\t\t\tisa = PBXNativeTarget;")
add(f"\t\t\tbuildConfigurationList = {target_configs} /* Build configuration list for PBXNativeTarget \"BBS1\" */;")
add("\t\t\tbuildPhases = (")
add(f"\t\t\t\t{sources_phase} /* Sources */,")
add(f"\t\t\t\t{frameworks_phase} /* Frameworks */,")
add(f"\t\t\t\t{resources_phase} /* Resources */,")
add("\t\t\t);")
add("\t\t\tbuildRules = (")
add("\t\t\t);")
add("\t\t\tdependencies = (")
add("\t\t\t);")
add("\t\t\tname = BBS1;")
add("\t\t\tproductName = BBS1;")
add(f"\t\t\tproductReference = {product} /* BBS1.app */;")
add("\t\t\tproductType = \"com.apple.product-type.application\";")
add("\t\t};")
add("/* End PBXNativeTarget section */")
add("")
add("/* Begin PBXProject section */")
add(f"\t\t{project_object} /* Project object */ = {{")
add("\t\t\tisa = PBXProject;")
add("\t\t\tattributes = {")
add("\t\t\t\tBuildIndependentTargetsInParallel = 1;")
add("\t\t\t\tLastSwiftUpdateCheck = 1600;")
add("\t\t\t\tLastUpgradeCheck = 1600;")
add("\t\t\t\tTargetAttributes = {")
add(f"\t\t\t\t\t{target} = {{")
add("\t\t\t\t\t\tCreatedOnToolsVersion = 16.0;")
add("\t\t\t\t\t};")
add("\t\t\t\t};")
add("\t\t\t};")
add(f"\t\t\tbuildConfigurationList = {project_configs} /* Build configuration list for PBXProject \"BBS1\" */;")
add("\t\t\tcompatibilityVersion = \"Xcode 14.0\";")
add("\t\t\tdevelopmentRegion = en;")
add("\t\t\thasScannedForEncodings = 0;")
add("\t\t\tknownRegions = (")
add("\t\t\t\ten,")
add("\t\t\t\tBase,")
add("\t\t\t\t\"zh-Hans\",")
add("\t\t\t);")
add(f"\t\t\tmainGroup = {main_group};")
add(f"\t\t\tproductRefGroup = {products_group} /* Products */;")
add("\t\t\tprojectDirPath = \"\";")
add("\t\t\tprojectRoot = \"\";")
add("\t\t\ttargets = (")
add(f"\t\t\t\t{target} /* BBS1 */,")
add("\t\t\t);")
add("\t\t};")
add("/* End PBXProject section */")
add("")
add("/* Begin PBXResourcesBuildPhase section */")
add(f"\t\t{resources_phase} /* Resources */ = {{")
add("\t\t\tisa = PBXResourcesBuildPhase;")
add("\t\t\tbuildActionMask = 2147483647;")
add("\t\t\tfiles = (")
add(f"\t\t\t\t{assets_build} /* Assets.xcassets in Resources */,")
add(f"\t\t\t\t{privacy_build} /* PrivacyInfo.xcprivacy in Resources */,")
add("\t\t\t);")
add("\t\t\trunOnlyForDeploymentPostprocessing = 0;")
add("\t\t};")
add("/* End PBXResourcesBuildPhase section */")
add("")
add("/* Begin PBXSourcesBuildPhase section */")
add(f"\t\t{sources_phase} /* Sources */ = {{")
add("\t\t\tisa = PBXSourcesBuildPhase;")
add("\t\t\tbuildActionMask = 2147483647;")
add("\t\t\tfiles = (")
for name in SWIFT_FILES:
    add(f"\t\t\t\t{swift_builds[name]} /* {name} in Sources */,")
add("\t\t\t);")
add("\t\t\trunOnlyForDeploymentPostprocessing = 0;")
add("\t\t};")
add("/* End PBXSourcesBuildPhase section */")
add("")
add("/* Begin XCBuildConfiguration section */")

project_common = [
    "ALWAYS_SEARCH_USER_PATHS = NO;",
    "CLANG_ANALYZER_NONNULL = YES;",
    "CLANG_ENABLE_MODULES = YES;",
    "CLANG_ENABLE_OBJC_ARC = YES;",
    "CLANG_WARN_BOOL_CONVERSION = YES;",
    "CLANG_WARN_CONSTANT_CONVERSION = YES;",
    "CLANG_WARN_DOCUMENTATION_COMMENTS = YES;",
    "CLANG_WARN_EMPTY_BODY = YES;",
    "CLANG_WARN_ENUM_CONVERSION = YES;",
    "CLANG_WARN_INFINITE_RECURSION = YES;",
    "CLANG_WARN_INT_CONVERSION = YES;",
    "CLANG_WARN_UNREACHABLE_CODE = YES;",
    "COPY_PHASE_STRIP = NO;",
    "ENABLE_STRICT_OBJC_MSGSEND = YES;",
    "GCC_C_LANGUAGE_STANDARD = gnu17;",
    "GCC_NO_COMMON_BLOCKS = YES;",
    "GCC_WARN_64_TO_32_BIT_CONVERSION = YES;",
    "GCC_WARN_ABOUT_RETURN_TYPE = YES_ERROR;",
    "GCC_WARN_UNDECLARED_SELECTOR = YES;",
    "GCC_WARN_UNINITIALIZED_AUTOS = YES_AGGRESSIVE;",
    "GCC_WARN_UNUSED_FUNCTION = YES;",
    "GCC_WARN_UNUSED_VARIABLE = YES;",
    "IPHONEOS_DEPLOYMENT_TARGET = 16.0;",
    "SDKROOT = iphoneos;",
]

project_debug_settings = project_common + [
    "DEBUG_INFORMATION_FORMAT = dwarf;",
    "ENABLE_TESTABILITY = YES;",
    "GCC_DYNAMIC_NO_PIC = NO;",
    "GCC_OPTIMIZATION_LEVEL = 0;",
    "GCC_PREPROCESSOR_DEFINITIONS = (",
    "\t\t\t\t\t\"DEBUG=1\",",
    "\t\t\t\t\t\"$(inherited)\",",
    "\t\t\t\t);",
    "MTL_ENABLE_DEBUG_INFO = INCLUDE_SOURCE;",
    "ONLY_ACTIVE_ARCH = YES;",
    "SWIFT_ACTIVE_COMPILATION_CONDITIONS = \"DEBUG $(inherited)\";",
    "SWIFT_OPTIMIZATION_LEVEL = \"-Onone\";",
]

project_release_settings = project_common + [
    "DEBUG_INFORMATION_FORMAT = \"dwarf-with-dsym\";",
    "ENABLE_NS_ASSERTIONS = NO;",
    "MTL_ENABLE_DEBUG_INFO = NO;",
    "SWIFT_COMPILATION_MODE = wholemodule;",
    "SWIFT_OPTIMIZATION_LEVEL = \"-O\";",
    "VALIDATE_PRODUCT = YES;",
]

target_settings = [
    "ASSETCATALOG_COMPILER_APPICON_NAME = AppIcon;",
    "ASSETCATALOG_COMPILER_GLOBAL_ACCENT_COLOR_NAME = AccentColor;",
    "CODE_SIGN_STYLE = Automatic;",
    "CURRENT_PROJECT_VERSION = 1;",
    "DEVELOPMENT_TEAM = \"\";",
    "ENABLE_PREVIEWS = YES;",
    "GENERATE_INFOPLIST_FILE = NO;",
    "INFOPLIST_FILE = BBS1/Info.plist;",
    "LD_RUNPATH_SEARCH_PATHS = (",
    "\t\t\t\t\t\"$(inherited)\",",
    "\t\t\t\t\t\"@executable_path/Frameworks\",",
    "\t\t\t\t);",
    "MARKETING_VERSION = 1.0.0;",
    "PRODUCT_BUNDLE_IDENTIFIER = org.bbs1.app.ios;",
    "PRODUCT_NAME = \"$(TARGET_NAME)\";",
    "SUPPORTED_PLATFORMS = \"iphoneos iphonesimulator\";",
    "SWIFT_EMIT_LOC_STRINGS = YES;",
    "SWIFT_VERSION = 5.0;",
    "TARGETED_DEVICE_FAMILY = \"1,2\";",
]


def emit_config(object_id: str, name: str, settings: list[str]) -> None:
    add(f"\t\t{object_id} /* {name} */ = {{")
    add("\t\t\tisa = XCBuildConfiguration;")
    add("\t\t\tbuildSettings = {")
    for setting in settings:
        add("\t\t\t\t" + setting)
    add("\t\t\t};")
    add(f"\t\t\tname = {name};")
    add("\t\t};")


emit_config(project_debug, "Debug", project_debug_settings)
emit_config(project_release, "Release", project_release_settings)
emit_config(target_debug, "Debug", target_settings)
emit_config(target_release, "Release", target_settings)
add("/* End XCBuildConfiguration section */")
add("")
add("/* Begin XCConfigurationList section */")
add(f"\t\t{project_configs} /* Build configuration list for PBXProject \"BBS1\" */ = {{")
add("\t\t\tisa = XCConfigurationList;")
add("\t\t\tbuildConfigurations = (")
add(f"\t\t\t\t{project_debug} /* Debug */,")
add(f"\t\t\t\t{project_release} /* Release */,")
add("\t\t\t);")
add("\t\t\tdefaultConfigurationIsVisible = 0;")
add("\t\t\tdefaultConfigurationName = Release;")
add("\t\t};")
add(f"\t\t{target_configs} /* Build configuration list for PBXNativeTarget \"BBS1\" */ = {{")
add("\t\t\tisa = XCConfigurationList;")
add("\t\t\tbuildConfigurations = (")
add(f"\t\t\t\t{target_debug} /* Debug */,")
add(f"\t\t\t\t{target_release} /* Release */,")
add("\t\t\t);")
add("\t\t\tdefaultConfigurationIsVisible = 0;")
add("\t\t\tdefaultConfigurationName = Release;")
add("\t\t};")
add("/* End XCConfigurationList section */")
add("\t};")
add(f"\trootObject = {project_object} /* Project object */;")
add("}")

PROJECT.mkdir(parents=True, exist_ok=True)
(PROJECT / "project.pbxproj").write_text("\n".join(lines) + "\n", encoding="utf-8")

scheme_dir = PROJECT / "xcshareddata" / "xcschemes"
scheme_dir.mkdir(parents=True, exist_ok=True)
scheme = f"""<?xml version="1.0" encoding="UTF-8"?>
<Scheme
   LastUpgradeVersion = "1600"
   version = "1.7">
   <BuildAction
      parallelizeBuildables = "YES"
      buildImplicitDependencies = "YES">
      <BuildActionEntries>
         <BuildActionEntry
            buildForTesting = "YES"
            buildForRunning = "YES"
            buildForProfiling = "YES"
            buildForArchiving = "YES"
            buildForAnalyzing = "YES">
            <BuildableReference
               BuildableIdentifier = "primary"
               BlueprintIdentifier = "{target}"
               BuildableName = "BBS1.app"
               BlueprintName = "BBS1"
               ReferencedContainer = "container:BBS1.xcodeproj">
            </BuildableReference>
         </BuildActionEntry>
      </BuildActionEntries>
   </BuildAction>
   <TestAction
      buildConfiguration = "Debug"
      selectedDebuggerIdentifier = "Xcode.DebuggerFoundation.Debugger.LLDB"
      selectedLauncherIdentifier = "Xcode.DebuggerFoundation.Launcher.LLDB"
      shouldUseLaunchSchemeArgsEnv = "YES">
   </TestAction>
   <LaunchAction
      buildConfiguration = "Debug"
      selectedDebuggerIdentifier = "Xcode.DebuggerFoundation.Debugger.LLDB"
      selectedLauncherIdentifier = "Xcode.DebuggerFoundation.Launcher.LLDB"
      launchStyle = "0"
      useCustomWorkingDirectory = "NO"
      ignoresPersistentStateOnLaunch = "NO"
      debugDocumentVersioning = "YES"
      debugServiceExtension = "internal"
      allowLocationSimulation = "YES">
      <BuildableProductRunnable runnableDebuggingMode = "0">
         <BuildableReference
            BuildableIdentifier = "primary"
            BlueprintIdentifier = "{target}"
            BuildableName = "BBS1.app"
            BlueprintName = "BBS1"
            ReferencedContainer = "container:BBS1.xcodeproj">
         </BuildableReference>
      </BuildableProductRunnable>
   </LaunchAction>
   <ProfileAction
      buildConfiguration = "Release"
      shouldUseLaunchSchemeArgsEnv = "YES"
      savedToolIdentifier = ""
      useCustomWorkingDirectory = "NO"
      debugDocumentVersioning = "YES">
      <BuildableProductRunnable runnableDebuggingMode = "0">
         <BuildableReference
            BuildableIdentifier = "primary"
            BlueprintIdentifier = "{target}"
            BuildableName = "BBS1.app"
            BlueprintName = "BBS1"
            ReferencedContainer = "container:BBS1.xcodeproj">
         </BuildableReference>
      </BuildableProductRunnable>
   </ProfileAction>
   <AnalyzeAction buildConfiguration = "Debug">
   </AnalyzeAction>
   <ArchiveAction
      buildConfiguration = "Release"
      revealArchiveInOrganizer = "YES">
   </ArchiveAction>
</Scheme>
"""
(scheme_dir / "BBS1.xcscheme").write_text(scheme, encoding="utf-8")
print(PROJECT)
