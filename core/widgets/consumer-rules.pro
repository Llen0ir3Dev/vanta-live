# Widget module consumer ProGuard rules
# Keep widget manifest and config classes for serialization
-keep class com.vanta.live.widgets.WidgetManifest { *; }
-keep class com.vanta.live.widgets.WidgetPermissions { *; }
-keep class com.vanta.live.widgets.WidgetConfig { *; }
-keep class com.vanta.live.widgets.WidgetTransform { *; }
-keep class com.vanta.live.widgets.AlertBoxConfig { *; }
-keep class com.vanta.live.widgets.EventListConfig { *; }
-keep class com.vanta.live.widgets.ChatOverlayConfig { *; }
-keep class com.vanta.live.widgets.GoalBarConfig { *; }
-keep class com.vanta.live.widgets.StreamLabelsConfig { *; }

# Keep event bus and event classes
-keep class com.vanta.live.widgets.WidgetEventBus { *; }
-keep class com.vanta.live.widgets.WidgetEvent { *; }
-keep class com.vanta.live.widgets.WidgetEvent$* { *; }
-keep class com.vanta.live.widgets.StreamStatus { *; }
-keep class com.vanta.live.widgets.StreamMetadata { *; }

# Keep runtime interfaces
-keep class com.vanta.live.widgets.WidgetRuntime { *; }
-keep class com.vanta.live.widgets.WidgetInstance { *; }
-keep class com.vanta.live.widgets.WidgetCapabilities { *; }
-keep class com.vanta.live.widgets.WidgetNetwork { *; }
-keep class com.vanta.live.widgets.WidgetStorage { *; }
-keep class com.vanta.live.widgets.WidgetEventAccess { *; }
-keep class com.vanta.live.widgets.WidgetMetadataAccess { *; }
-keep class com.vanta.live.widgets.WidgetControlAccess { *; }

# Keep built-in widgets
-keep class com.vanta.live.widgets.BuiltInWidgets { *; }
-keep class com.vanta.live.widgets.WidgetRegistry { *; }

# Keep store classes
-keep class com.vanta.live.widgets.WidgetStore { *; }
-keep class com.vanta.live.widgets.WidgetEntry { *; }
-keep class com.vanta.live.widgets.WidgetStoreData { *; }