-- Sends every key to the app
local function forward(e)
    if e.event ~= "up" then
        mp.commandv("script-message", "st-key", e.event, e.key_name or "", e.key_text or "")
    end
end
local function add(name)
    mp.add_forced_key_binding(name, "st-" .. name, forward, {complex = true, repeatable = true})
end
for _, name in ipairs({"UP", "DOWN", "LEFT", "RIGHT", "ENTER", "KP_ENTER", "ESC", "BS", "DEL", "TAB", "MENU", "HOME", "PGUP", "PGDWN", "F1", "F5",
    "F11", "Alt+ENTER", "Ctrl+f", "Ctrl+q", "PLAY", "PAUSE", "PLAYPAUSE", "PLAYONLY", "PAUSEONLY", "STOP", "FORWARD", "REWIND", "NEXT", "PREV",
    "SEARCH", "MBTN_LEFT", "MBTN_RIGHT", "MBTN_BACK", "WHEEL_UP", "WHEEL_DOWN", "ANY_UNICODE"}) do
    add(name)
end

-- The app is gone
local missed = 0
mp.register_script_message("st-alive", function() missed = 0 end)
mp.add_periodic_timer(5, function()
    missed = missed + 1
    if missed > 5 then
        mp.command("quit")
    end
end)
