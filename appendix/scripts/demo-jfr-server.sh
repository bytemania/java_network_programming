#!/usr/bin/env bash
# Records MoodyShop, removes the environment from the recording, and talks to JfrServer (Listing
# appjfr-jfrserver) by hand: hello, the list of tools, and both tools. Nothing leaves the machine.
# To connect Claude Code instead (Listing appjfr-connect; this sends what it reads to the
# provider of the model), see the commands printed at the end.
set -euo pipefail

source "$(dirname "$0")/jfr-demo-common.sh"

record_moody > /dev/null
run "jfr scrub --exclude-events InitialEnvironmentVariable,InitialSystemProperty,JVMInformation,SystemProcess moody.jfr last.jfr"

{
    echo '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}'
    echo '{"jsonrpc":"2.0","method":"notifications/initialized"}'
    echo '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'
    echo '{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"long_waits"}}'
    echo '{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"thread_dump"}}'
} > "$DIR/requests"
echo
echo "\$ java com.net.appd.JfrServer last.jfr < requests    (long answers are cut)"
clean_java -cp "$CLASSES" com.net.appd.JfrServer "$DIR/last.jfr" < "$DIR/requests" | cut -c1-300

cat <<HINT

To ask Claude Code, in the folder of your project, with a recording that you have cleaned:
  claude mcp add --scope project jfr -- java -cp $CLASSES com.net.appd.JfrServer /path/last.jfr
  claude --tools "Read" --allowedTools "mcp__jfr,Read"
HINT
