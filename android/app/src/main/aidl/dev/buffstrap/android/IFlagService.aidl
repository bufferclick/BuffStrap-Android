package dev.buffstrap.android;
interface IFlagService {
    void destroy() = 16777114;
    String apply(String json, int userId) = 1;
    String restore(int userId) = 2;
}
