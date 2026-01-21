package com.example.tomatomall.service.serviceImpl;

import com.example.tomatomall.enums.UserRole;
import com.example.tomatomall.exception.TomatoMallException;
import com.example.tomatomall.po.Account;
import com.example.tomatomall.po.MemberPoints;
import com.example.tomatomall.repository.AccountRepository;
import com.example.tomatomall.repository.CartRepository;
import com.example.tomatomall.repository.MemberPointsRepository;
import com.example.tomatomall.service.AccountService;
import com.example.tomatomall.util.MyBeanUtil;
import com.example.tomatomall.util.TokenUtil;
import com.example.tomatomall.vo.accounts.AccountVO;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Optional;

@Service
public class AccountServiceImpl implements AccountService {

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    TokenUtil tokenUtil;

    @Autowired
    CartRepository cartRepository;

    @Autowired
    MemberPointsRepository memberPointsRepository;

    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;

    @Autowired
    private SimpUserRegistry simpUserRegistry;

    @Autowired
    private com.example.tomatomall.repository.SchoolVerificationRepository schoolVerificationRepository;
    @Autowired
    private com.example.tomatomall.repository.SchoolRepository schoolRepository;

    @Override
    public String register(AccountVO accountVO)
    {
        Optional<Account> account = accountRepository.findByUsername(accountVO.getUsername());
        if (account.isPresent()) {
            throw TomatoMallException.usernameAlreadyExists();
        }

        // 验证并规范化角色
        if (accountVO.getRole() == null || accountVO.getRole().trim().isEmpty()) {
            accountVO.setRole(UserRole.CUSTOMER.name()); // 默认角色
        } else {
            // 验证角色是否有效
            if (!UserRole.isValid(accountVO.getRole())) {
                throw TomatoMallException.invalidRole();
            }
        }

        String rawPassword = accountVO.getPassword();
        String encodedPassword = passwordEncoder.encode(rawPassword);

        Account newAccount = accountVO.toPO();
        newAccount.setCreateTime(new Date());
        newAccount.setPassword(encodedPassword);

        // 保证注册用户默认成为会员且绑定最低等级
        if (newAccount.getMemberLevelId() == null) {
            newAccount.setMemberLevelId(1);
        }
        newAccount.setIsMember(true);
        accountRepository.save(newAccount);

        // 初始化会员积分记录（确保当前等级为最低等级）
        MemberPoints points = new MemberPoints();
        points.setUserId(newAccount.getId());
        points.setCurrentLevelId(newAccount.getMemberLevelId());
        points.setCreateTime(new Date());
        points.setUpdateTime(new Date());
        memberPointsRepository.save(points);

        return "注册成功";
    }

    @Override
    public String login(AccountVO accountVO)
    {
        Optional<Account> account = accountRepository.findByUsername(accountVO.getUsername());
        if (account.isPresent()) {
            // 使用 passwordEncoder 比较原始密码和数据库中加密后的密码
           if(passwordEncoder.matches(accountVO.getPassword(), account.get().getPassword())) {
               // 检查是否有其他活跃会话（单点登录检测）
               boolean hasActiveSession = tokenUtil.hasActiveToken(account.get().getId());

               // 单点登录：使该用户之前的所有token失效
               tokenUtil.invalidateUserTokens(account.get().getId());

               // 生成新的token（在清理旧token之后，确保新token不会被清理）
               String newToken = tokenUtil.generateToken(account.get());

               // 如果有其他活跃会话，延迟发送单点登录通知
               // 给当前用户的WebSocket连接建立一点时间，避免自己收到通知
               if (hasActiveSession) {
                   // 延迟500ms发送通知，让当前用户的连接建立完成
                   final Integer userId = account.get().getId();
                   new Thread(() -> {
                       try {
                           Thread.sleep(500);
                           sendSingleLoginNotification(userId);
                       } catch (InterruptedException e) {
                           Thread.currentThread().interrupt();
                           System.err.println("Interrupted while sending single login notification for user: " + userId);
                       }
                   }).start();
               }

               return newToken;
           } else {
               throw TomatoMallException.passwordError();
           }
        }
        else {
            throw TomatoMallException.usernameNotFind();
        }
    }

    @Override
    public AccountVO getUser(String username)
    {
        System.out.println(username);
        Optional<Account> account = accountRepository.findByUsername(username);
        System.out.println(account);
        if(account.isPresent())
            return account.get().toVO();
        else
            throw  TomatoMallException.usernameNotFind();
    }

    @Override
    public AccountVO getUserById(Integer id) {
        Optional<Account> account = accountRepository.findById(id);
        if (account.isPresent()) {
            return account.get().toVO();
        } else {
            throw TomatoMallException.usernameNotFind();
        }
    }
    @Override
    public com.example.tomatomall.vo.accounts.UserSchoolVO getUserSchool(String username) {
        AccountVO base = getUser(username);
        Integer userId = base.getId();
        return buildUserSchoolVOByUserId(userId);
    }

    @Override
    public com.example.tomatomall.vo.accounts.UserSchoolVO getUserSchoolById(Integer id) {
        return buildUserSchoolVOByUserId(id);
    }

    // helper to build UserSchoolVO from userId
    private com.example.tomatomall.vo.accounts.UserSchoolVO buildUserSchoolVOByUserId(Integer userId) {
        com.example.tomatomall.vo.accounts.UserSchoolVO vo = new com.example.tomatomall.vo.accounts.UserSchoolVO();
        java.util.Optional<com.example.tomatomall.po.SchoolVerification> svOpt = schoolVerificationRepository.findByUserId(userId);
        if (svOpt.isPresent()) {
            com.example.tomatomall.po.SchoolVerification sv = svOpt.get();
            boolean certified = sv.getStatus() != null && "VERIFIED".equalsIgnoreCase(sv.getStatus());
            vo.setSchoolCertified(certified);
            vo.setSchoolName(sv.getSchoolName());
            if (certified && sv.getSchoolName() != null) {
                try {
                    org.springframework.data.domain.Page<com.example.tomatomall.po.School> sp = schoolRepository.findByNameContainingIgnoreCase(sv.getSchoolName(), org.springframework.data.domain.PageRequest.of(0,1));
                    if (sp != null && sp.hasContent()) {
                        com.example.tomatomall.po.School s = sp.getContent().get(0);
                        vo.setSchoolCode(s.getCode());
                        vo.setCityCode(s.getCityCode());
                        vo.setCityName(s.getCityName());
                    }
                } catch (Exception ignored) {}
            }
        } else {
            vo.setSchoolCertified(false);
        }
        return vo;
    }

    @Override
    public AccountVO updateUser(AccountVO accountVO)
    {
        Optional<Account> opAccount = accountRepository.findByUsername(accountVO.getUsername());
        if(!opAccount.isPresent())
            throw TomatoMallException.usernameNotFind();
        if(accountVO.getUsername() == null)
        {
            throw TomatoMallException.lackOfUsername();
        }
        Account account = opAccount.get();
        account.setUsername(accountVO.getUsername());

        BeanUtils.copyProperties(accountVO,account, MyBeanUtil.getNullPropertyNames(accountVO));

        // 单独处理 role 字段，确保使用枚举转换
        if(accountVO.getRole() != null) {
            account.setRole(UserRole.fromString(accountVO.getRole()));
        }

        if(accountVO.getPassword() != null)
            account.setPassword(passwordEncoder.encode(account.getPassword()));

        accountRepository.save(account);

        return account.toVO();
    }

    /**
     * 发送单点登录通知给旧客户端
     * 使用纯定向发送机制，不再使用广播，确保通知只发送给目标用户
     */
    private void sendSingleLoginNotification(Integer userId) {
        try {
            // 创建通知消息
            java.util.Map<String, Object> notification = new java.util.HashMap<>();
            notification.put("type", "FORCE_LOGOUT");
            notification.put("message", "您的账号在其他设备上登录，您已被迫下线");
            notification.put("timestamp", System.currentTimeMillis());
            notification.put("reason", "single_login");

            // 检查用户是否有活跃的WebSocket会话
            SimpUser simpUser = simpUserRegistry.getUser(userId.toString());
            if (simpUser != null && !simpUser.getSessions().isEmpty()) {
                System.out.println("Found " + simpUser.getSessions().size() + " active WebSocket sessions for user: " + userId);

                try {
                    // 使用定向发送到用户的专用单点登录队列
                    simpMessagingTemplate.convertAndSendToUser(
                        userId.toString(),
                        "/queue/single-login",  // 专用队列，只用于单点登录通知
                        notification
                    );
                    System.out.println("Sent single login notification to user: " + userId + " at " + new java.util.Date());
                } catch (Exception sendError) {
                    System.err.println("Direct send failed for user " + userId + ": " + sendError.getMessage());

                    // 重试机制：延迟1秒后重试一次
                    final Integer retryUserId = userId;
                    final java.util.Map<String, Object> retryNotification = notification;
                    new Thread(() -> {
                        try {
                            Thread.sleep(1000); // 等待1秒
                            simpMessagingTemplate.convertAndSendToUser(
                                retryUserId.toString(),
                                "/queue/single-login",
                                retryNotification
                            );
                            System.out.println("Retry succeeded: sent single login notification to user: " + retryUserId);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            System.err.println("Retry interrupted for user: " + retryUserId);
                        } catch (Exception retryError) {
                            System.err.println("Retry failed for user " + retryUserId + ": " + retryError.getMessage());
                        }
                    }).start();
                }
            } else {
                System.out.println("No active WebSocket sessions found for user: " + userId + ", skipping notification");
            }

        } catch (Exception e) {
            System.err.println("Failed to send single login notification to user " + userId + ": " + e.getMessage());
            e.printStackTrace();
        }
    }
}
