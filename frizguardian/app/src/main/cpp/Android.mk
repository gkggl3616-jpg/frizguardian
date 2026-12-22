LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := frizscan
LOCAL_SRC_FILES := scanner.cpp
LOCAL_CPPFLAGS := -std=c++20 -Wall -Wextra -Wpedantic
include $(BUILD_SHARED_LIBRARY)
