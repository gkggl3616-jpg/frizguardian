LOCAL_PATH := $(call my-dir)
include $(CLEAR_VARS)
LOCAL_MODULE := frizvm_probe
LOCAL_SRC_FILES := vm_probe.cpp
LOCAL_CPPFLAGS := -std=c++20 -Wall -Wextra -Wpedantic
include $(BUILD_SHARED_LIBRARY)
