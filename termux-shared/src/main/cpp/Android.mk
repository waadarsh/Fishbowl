LOCAL_PATH:= $(call my-dir)
include $(CLEAR_VARS)
LOCAL_LDLIBS := -llog
LOCAL_MODULE := local-socket
LOCAL_SRC_FILES := local-socket.cpp
include $(BUILD_SHARED_LIBRARY)

# Preloaded into the server processes so their Termux file paths resolve inside this app
include $(CLEAR_VARS)
LOCAL_MODULE := pathfix
LOCAL_SRC_FILES := pathfix.c
LOCAL_LDLIBS := -ldl
LOCAL_LDFLAGS := -Wl,-z,max-page-size=16384
include $(BUILD_SHARED_LIBRARY)
