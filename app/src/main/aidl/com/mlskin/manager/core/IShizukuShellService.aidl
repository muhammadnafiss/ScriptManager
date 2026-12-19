package com.mlskin.manager.core;

interface IShizukuShellService {
    String[] execScript(String script) = 1;
    void destroy() = 16777114;
}
