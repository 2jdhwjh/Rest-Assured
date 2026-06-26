import java.util.Scanner;
import java.util.LinkedList;
import java.util.TreeSet;

// 注意类名必须为 Main, 不要有任何 package xxx 信息
public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        int[] p = new int[n + 1];
        int[] q = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            p[i] = in.nextInt();
            q[i] = in.nextInt();
        }

        boolean[] visited = new boolean[n + 1];  // 是否已进入过小队
        boolean[] finished = new boolean[n + 1]; // 是否已完成任务
        LinkedList<Integer> team = new LinkedList<>(); // 护送小队队列
        long[] ans = new long[n + 1];            // 每位玩家的持伞移动时间

        // 初始化：1号玩家是初始持伞人
        visited[1] = true;
        team.add(1);
        long pos = p[1];  // 妖伞当前坐标
        int holder = 1;   // 当前持伞人编号

        while (true) {
            // 检查所有玩家是否都已完成任务
            boolean allDone = true;
            for (int i = 1; i <= n; i++) {
                if (!finished[i]) {
                    allDone = false;
                    break;
                }
            }
            if (allDone) break;

            int target = q[holder];
            long dist = Math.abs((long) target - pos);
            ans[holder] += dist; // 累计持伞人移动贡献

            TreeSet<Integer> events = new TreeSet<>();

            // 收集路径上所有事件点：所有玩家的出生点+终点（只要在路径上）
            // 避免遗漏中途入队玩家的终点事件
            if (target > pos) { // 向右：开区间(pos, 闭区间target]
                for (int j = 1; j <= n; j++) {
                    if (!visited[j] && p[j] > pos && p[j] <= target) {
                        events.add(p[j]);
                    }
                    if (q[j] > pos && q[j] <= target) {
                        events.add(q[j]);
                    }
                }
            } else if (target < pos) { // 向左：闭区间[target, 开区间pos)
                for (int j = 1; j <= n; j++) {
                    if (!visited[j] && p[j] >= target && p[j] < pos) {
                        events.add(p[j]);
                    }
                    if (q[j] >= target && q[j] < pos) {
                        events.add(q[j]);
                    }
                }
            }
            // target == pos 时无移动，无事件

            // 按移动顺序处理事件
            if (target > pos) {
                // 向右：从小到大
                for (int x : events) {
                    // 优先处理入队，按编号从小到大
                    for (int j = 1; j <= n; j++) {
                        if (!visited[j] && p[j] == x) {
                            team.add(j);
                            visited[j] = true;
                        }
                    }
                    // 再处理任务完成标记
                    for (int j : team) {
                        if (!finished[j] && q[j] == x) {
                            finished[j] = true;
                        }
                    }
                }
            } else if (target < pos) {
                // 向左：从大到小
                for (int x : events.descendingSet()) {
                    for (int j = 1; j <= n; j++) {
                        if (!visited[j] && p[j] == x) {
                            team.add(j);
                            visited[j] = true;
                        }
                    }
                    for (int j : team) {
                        if (!finished[j] && q[j] == x) {
                            finished[j] = true;
                        }
                    }
                }
            }

            // 到达终点，当前持伞人完成并离队
            team.remove(Integer.valueOf(holder));
            pos = target;

            // 清理队首已完成的玩家
            while (!team.isEmpty() && finished[team.peek()]) {
                team.poll();
            }

            // 选举下一任持伞人
            if (!team.isEmpty()) {
                holder = team.peek();
            } else {
                // 小队为空，找编号最小的未参与玩家
                int next = -1;
                for (int j = 1; j <= n; j++) {
                    if (!visited[j]) {
                        next = j;
                        break;
                    }
                }
                if (next == -1) break;
                // 玩家跑向妖伞拾取，这段时间伞静止，不计入贡献
                visited[next] = true;
                team.add(next);
                holder = next;
            }
        }

        // 输出结果
        for (int i = 1; i <= n; i++) {
            System.out.print(ans[i] + " ");
        }
        System.out.println();
    }
}